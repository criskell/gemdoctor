import argparse, contextlib, csv, io, os, re, subprocess, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

parser = argparse.ArgumentParser(description='Train the moan classifier on top of EfficientAT mn04_as.')
parser.add_argument('--efficientat', required=True, type=Path, help='clone of fschmid56/EfficientAT')
parser.add_argument('--weights', required=True, type=Path, help='mn04_as_mAP_432.pt')
parser.add_argument('--data', type=Path, help='.npz with precomputed positive_* and negative_* embeddings')
parser.add_argument('--positives', nargs='+', type=Path, default=[], help='audio files or folders with moans')
parser.add_argument('--negatives', nargs='+', type=Path, default=[], help='your own normal audio')
parser.add_argument('--nonspeech', type=Path, help='Nonspeech7k train.zip')
parser.add_argument('--nonspeech-csv', type=Path)
parser.add_argument('--nonspeech-test-csv', type=Path)
parser.add_argument('--vocalsound', type=Path, help='VocalSound 44.1 kHz zip')
parser.add_argument('--local-share', type=float, default=0.7, help='weight of your own audio among the negatives')
parser.add_argument('--threshold', type=float, default=0.76)
parser.add_argument('--output', type=Path, default=ROOT / 'extension/ai')
args = parser.parse_args()
if args.nonspeech and not (args.nonspeech_csv and args.nonspeech_test_csv):
    parser.error('--nonspeech needs --nonspeech-csv and --nonspeech-test-csv')
for name, value in vars(args).items():
    if isinstance(value, Path):
        setattr(args, name, value.resolve())
    elif isinstance(value, list):
        setattr(args, name, [path.resolve() for path in value])

sys.path.append(str(args.efficientat))
os.chdir(args.efficientat)

import numpy as np
import torch
import torch.nn as nn
import torchaudio
from models.mn.model import get_model

RATE = 32000
WINDOW = RATE * 5
HOP = WINDOW // 2
MAX_SECONDS = 60
BLOCKS = 7
EXTENSIONS = {'.ogg', '.oga', '.opus', '.wav', '.mp3', '.mp4', '.m4a'}


class Features(nn.Module):
    def __init__(self):
        super().__init__()
        with contextlib.redirect_stdout(io.StringIO()):
            self.net = get_model(width_mult=0.4, pretrained_name=None)
        self.net.load_state_dict(torch.load(args.weights, map_location='cpu', weights_only=True))
        mel, _ = torchaudio.compliance.kaldi.get_mel_banks(128, 1024, RATE, 0.0, 15000.0, vtln_low=100.0,
                                                           vtln_high=-500.0, vtln_warp_factor=1.0)
        self.register_buffer('mel', nn.functional.pad(mel, (0, 1)))
        window = torch.zeros(1024)
        window[112:912] = torch.hann_window(800, periodic=False)
        angle = 2 * np.pi * torch.arange(513)[:, None] * torch.arange(1024)[None] / 1024
        self.register_buffer('real', (torch.cos(angle) * window)[:, None])
        self.register_buffer('imag', (torch.sin(angle) * window)[:, None])
        self.register_buffer('emphasis', torch.tensor([[[-0.97, 1.0]]]))

    def forward(self, audio):
        x = nn.functional.conv1d(audio[:, None], self.emphasis)
        x = nn.functional.pad(x, (512, 512), mode='reflect')
        power = nn.functional.conv1d(x, self.real, stride=320) ** 2 + nn.functional.conv1d(x, self.imag, stride=320) ** 2
        spec = ((torch.matmul(self.mel, power) + 1e-5).log() + 4.5) / 5
        features = self.net(spec[:, None])[1].reshape(1, -1)
        return features / features.norm()


class Classifier(nn.Module):
    def __init__(self, features, head):
        super().__init__()
        self.features = features
        mean, sd, weight, bias = head
        for name, value in (('mean', mean), ('sd', sd), ('weight', weight)):
            self.register_buffer(name, torch.tensor(value, dtype=torch.float32))
        self.bias = float(bias)

    def forward(self, audio):
        z = (self.features(audio) - self.mean) / self.sd
        return torch.sigmoid((z / z.norm()) @ self.weight + self.bias)


features = Features().eval()


def decode(source):
    data = source if isinstance(source, bytes) else None
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', '-' if data else str(source), '-t', str(MAX_SECONDS), '-vn',
                          '-ac', '1', '-ar', str(RATE), '-f', 'f32le', '-'], input=data, capture_output=True).stdout
    pcm = np.frombuffer(raw[:len(raw) // 4 * 4], dtype=np.float32)
    return (np.clip(pcm, -1, 1) * 32767).astype(np.int16).astype(np.float32) / 32767


def embed(sources):
    result = []
    for source in sources:
        pcm = decode(source)
        if len(pcm) < RATE // 2:
            continue
        starts = [0]
        while starts[-1] + 2 * HOP < len(pcm):
            starts.append(starts[-1] + HOP)
        with torch.no_grad():
            result.append(np.stack([features(torch.from_numpy(np.resize(pcm[at:at + WINDOW], WINDOW))[None])[0].numpy()
                                    for at in starts]))
    return result


def audio_files(paths):
    found = [file for path in paths for file in (sorted(path.rglob('*')) if path.is_dir() else [path])]
    return [file for file in found if file.suffix.lower() in EXTENSIONS]


def from_zip(path, wanted):
    with zipfile.ZipFile(path) as archive:
        names = [name for name in archive.namelist()
                 if name.lower().endswith('.wav') and '__MACOSX' not in name and wanted(os.path.basename(name))]
        return embed(archive.read(name) for name in names)


def table(path):
    with open(path) as file:
        return list(csv.DictReader(file))


def fit(positives, sources, shares):
    x = np.concatenate(positives + sum(sources, []))
    y = np.zeros(len(x))
    y[:sum(map(len, positives))] = 1
    mean, sd = x.mean(0), x.std(0) + 1e-6
    z = (x - mean) / sd
    z = (z / np.linalg.norm(z, axis=1, keepdims=True)).astype(np.float32)
    sizes = [sum(map(len, source)) for source in sources]
    share = np.concatenate([np.full(int(y.sum()), 0.5 / y.sum())] +
                           [np.full(size, 0.5 * part / size) for size, part in zip(sizes, shares)]).astype(np.float32)
    weight, bias = np.zeros(z.shape[1], np.float32), 0.0
    for _ in range(400):
        error = (1 / (1 + np.exp(-(z @ weight + bias))) - y).astype(np.float32) * share
        weight -= 3 * (z.T @ error + 0.001 * weight)
        bias -= 3 * error.sum()
    return mean, sd, weight, bias


def score(head, windows):
    mean, sd, weight, bias = head
    z = (windows - mean) / sd
    z /= np.linalg.norm(z, axis=1, keepdims=True)
    return float((1 / (1 + np.exp(-(z @ weight + bias)))).max())


positives, local = [], []
if args.data:
    with np.load(args.data) as saved:
        positives = [saved[key] for key in sorted(saved.files) if key.startswith('positive')]
        local = [saved[key] for key in sorted(saved.files) if key.startswith('negative')]
positives += embed(audio_files(args.positives))
local += embed(audio_files(args.negatives))
if len(positives) < 2 or len(local) < BLOCKS:
    sys.exit(f'need at least 2 moans and {BLOCKS} normal audios of your own')

public = []
if args.nonspeech:
    held_out = {row['File_ID'] for row in table(args.nonspeech_test_csv)}
    allowed = {row['Filename'] for row in table(args.nonspeech_csv)
               if 'freesound' in row['source'] and row['File ID'] not in held_out}
    public.append(from_zip(args.nonspeech, allowed.__contains__))
if args.vocalsound:
    public.append(from_zip(args.vocalsound, lambda name: int(name[1:5]) % 2))

local_share = args.local_share if public else 1.0
shares = [local_share] + [(1 - local_share) / max(len(public), 1)] * len(public)

unseen_positives = [score(fit(positives[:i] + positives[i + 1:], [local, *public], shares), item)
                    for i, item in enumerate(positives)]
blocks = np.arange(len(local)) * BLOCKS // len(local)
unseen_negatives = []
for block in range(BLOCKS):
    head = fit(positives, [[item for item, b in zip(local, blocks) if b != block], *public], shares)
    unseen_negatives += [score(head, item) for item, b in zip(local, blocks) if b == block]

print(f'unseen moans: {sorted(round(value, 3) for value in unseen_positives)}')
print(f'at {args.threshold}: moans caught {sum(v > args.threshold for v in unseen_positives)}/{len(positives)}, '
      f'own normal audio flagged {sum(v > args.threshold for v in unseen_negatives)}/{len(local)}')

args.output.mkdir(parents=True, exist_ok=True)
graph = Classifier(features, fit(positives, [local, *public], shares)).eval()
with torch.no_grad():
    torch.onnx.export(graph, torch.zeros(1, WINDOW), str(args.output / 'gemido.onnx'), input_names=['audio'],
                      output_names=['score'], opset_version=17, dynamo=False)
offscreen = args.output / 'offscreen.js'
if offscreen.exists():
    offscreen.write_text(re.sub(r'const THRESHOLD = [\d.]+;', f'const THRESHOLD = {args.threshold};', offscreen.read_text()))
