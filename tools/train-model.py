import argparse, contextlib, io, os, re, subprocess, sys
from pathlib import Path

parser = argparse.ArgumentParser(description='Train the moan classifier on top of EfficientAT mn04_as.')
parser.add_argument('--efficientat', required=True, type=Path)
parser.add_argument('--weights', required=True, type=Path)
parser.add_argument('--positives', required=True, nargs='+', type=Path)
parser.add_argument('--negatives', required=True, nargs='+', type=Path)
parser.add_argument('--output', type=Path, default=Path(__file__).resolve().parent.parent / 'extension/ai')
parser.add_argument('--allowed-false-alarms', type=float, default=0.015)
args = parser.parse_args()
for name in ('efficientat', 'weights', 'output'):
    setattr(args, name, getattr(args, name).resolve())
args.positives = [path.resolve() for path in args.positives]
args.negatives = [path.resolve() for path in args.negatives]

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
FOLDS = 5
EXTENSIONS = {'.ogg', '.oga', '.opus', '.wav', '.mp3', '.mp4', '.m4a'}


def audio_files(paths):
    found = [file for path in paths for file in (sorted(path.rglob('*')) if path.is_dir() else [path])]
    return [file for file in found if file.suffix.lower() in EXTENSIONS]


def windows(file):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-t', str(MAX_SECONDS), '-i', str(file), '-vn', '-ac', '1',
                          '-ar', str(RATE), '-f', 'f32le', '-'], capture_output=True).stdout
    pcm = np.frombuffer(raw[:len(raw) // 4 * 4], dtype=np.float32)
    if len(pcm) < RATE // 2:
        return []
    starts = [0]
    while starts[-1] + HOP < len(pcm):
        starts.append(starts[-1] + HOP)
    return [np.resize(pcm[at:at + WINDOW], WINDOW).copy() for at in starts]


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


def train(positives, negatives):
    x = np.concatenate(positives + negatives)
    y = np.concatenate([np.ones(sum(map(len, positives))), np.zeros(sum(map(len, negatives)))])
    mean, sd = x.mean(0), x.std(0) + 1e-6
    z = (x - mean) / sd
    z /= np.linalg.norm(z, axis=1, keepdims=True)
    share = np.where(y == 1, 0.5 / y.sum(), 0.5 / (len(y) - y.sum()))
    weight, bias = np.zeros(x.shape[1]), 0.0
    for _ in range(400):
        error = (1 / (1 + np.exp(-(z @ weight + bias))) - y) * share
        weight -= 3 * (z.T @ error + 0.001 * weight)
        bias -= 3 * error.sum()
    return mean, sd, weight, bias


def score(head, embeddings):
    mean, sd, weight, bias = head
    z = (embeddings - mean) / sd
    z /= np.linalg.norm(z, axis=1, keepdims=True)
    return float((1 / (1 + np.exp(-(z @ weight + bias)))).max())


features = Features().eval()


def embed(files):
    result = []
    for file in files:
        parts = windows(file)
        if parts:
            with torch.no_grad():
                result.append(np.stack([features(torch.from_numpy(part)[None])[0].numpy() for part in parts]))
    return result


positives = embed(audio_files(args.positives))
negatives = embed(audio_files(args.negatives))
if len(positives) < 2 or len(negatives) < FOLDS:
    sys.exit(f'need at least 2 positives and {FOLDS} negatives')

unseen_positives = [score(train(positives[:i] + positives[i + 1:], negatives), item) for i, item in enumerate(positives)]
unseen_negatives = []
for fold in range(FOLDS):
    head = train(positives, [item for i, item in enumerate(negatives) if i % FOLDS != fold])
    unseen_negatives += [score(head, item) for i, item in enumerate(negatives) if i % FOLDS == fold]
allowed = int(args.allowed_false_alarms * len(negatives))
threshold = round(sorted(unseen_negatives, reverse=True)[allowed] + 1e-3, 3)

print(f'threshold {threshold}')
print(f'unseen positives caught: {sum(s > threshold for s in unseen_positives)}/{len(positives)}')
print(f'unseen negatives flagged: {sum(s > threshold for s in unseen_negatives)}/{len(negatives)}')

args.output.mkdir(parents=True, exist_ok=True)
graph = Classifier(features, train(positives, negatives)).eval()
with torch.no_grad():
    torch.onnx.export(graph, torch.zeros(1, WINDOW), str(args.output / 'gemido.onnx'), input_names=['audio'],
                      output_names=['score'], opset_version=17, dynamo=False)
offscreen = args.output / 'offscreen.js'
if offscreen.exists():
    offscreen.write_text(re.sub(r'const THRESHOLD = [\d.]+;', f'const THRESHOLD = {threshold};', offscreen.read_text()))
