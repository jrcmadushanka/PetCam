"""Builds Pet Cam's bundled attention sounds into data/audio/src/main/res/raw.

Every sound is either
  * a CC0 recording from Freesound (license verified on the sound's own page), or
  * generated here from scratch (original work, dedicated to the public domain under CC0).

Run from the repository root:
    python -m venv .venv-sounds && .venv-sounds/Scripts/pip install numpy soundfile
    .venv-sounds/Scripts/python tools/sounds/build_sounds.py

Recordings are downloaded once into build/sound-cache (not committed). Each sound is trimmed to
its audible part, faded, loudness-matched and written as mono OGG Vorbis.
"""
from __future__ import annotations

import io
import pathlib
import sys
import urllib.request

import numpy as np
import soundfile as sf

ROOT = pathlib.Path(__file__).resolve().parents[2]
RAW = ROOT / "data/audio/src/main/res/raw"
CACHE = ROOT / "build/sound-cache"
RATE = 44_100
TARGET_RMS_DB = -18.0   # loudness of the audible part, so sounds play at similar volume
PEAK_CEILING_DB = -1.0

# key -> (Freesound page, preview URL, author, title, max seconds)
RECORDINGS: dict[str, tuple[str, str, str, str, float]] = {
    "dog_bark": ("https://freesound.org/people/haulaway/sounds/630648/", "https://cdn.freesound.org/previews/630/630648_7228277-hq.mp3", "haulaway", "single bark - small to medium dog", 2.0),
    "dog_small_dog_yap": ("https://freesound.org/people/giddster/sounds/484297/", "https://cdn.freesound.org/previews/484/484297_1738686-hq.mp3", "giddster", "Small dog bark", 2.2),
    "dog_big_dog_bark": ("https://freesound.org/people/Mrthenoronha/sounds/420448/", "https://cdn.freesound.org/previews/420/420448_2402876-hq.mp3", "Mrthenoronha", "Barking 3.wav", 1.5),
    "dog_puppy_whine": ("https://freesound.org/people/AustinXYZ/sounds/350593/", "https://cdn.freesound.org/previews/350/350593_6433555-hq.mp3", "AustinXYZ", "Chihuahua Puppy Whine", 1.5),
    "dog_howl": ("https://freesound.org/people/Jace/sounds/155322/", "https://cdn.freesound.org/previews/155/155322_60285-hq.mp3", "Jace", "Dog single howl", 2.6),
    "cat_meow": ("https://freesound.org/people/tuberatanka/sounds/110011/", "https://cdn.freesound.org/previews/110/110011_1537422-hq.mp3", "tuberatanka", "cat meow", 2.0),
    "cat_kitten_mew": ("https://freesound.org/people/Breviceps/sounds/448084/", "https://cdn.freesound.org/previews/448/448084_9159316-hq.mp3", "Breviceps", "Cute Kitten Meow", 1.2),
    "cat_trill": ("https://freesound.org/people/MBPL/sounds/668825/", "https://cdn.freesound.org/previews/668/668825_14585550-hq.mp3", "MBPL", "Cat trill 4", 1.2),
    "cat_pspsps": ("https://freesound.org/people/qubodup/sounds/848679/", "https://cdn.freesound.org/previews/848/848679_71257-hq.mp3", "qubodup", "Pspsps", 1.2),
    "toy_squeaky_toy": ("https://freesound.org/people/Breviceps/sounds/483922/", "https://cdn.freesound.org/previews/483/483922_9159316-hq.mp3", "Breviceps", "Squeaky Toy #4", 1.6),
    "toy_quick_squeak": ("https://freesound.org/people/qubodup/sounds/861826/", "https://cdn.freesound.org/previews/861/861826_71257-hq.mp3", "qubodup", "Squeaky Toy 8", 0.8),
    "toy_clicker": ("https://freesound.org/people/Dioram/sounds/844615/", "https://cdn.freesound.org/previews/844/844615_2306688-hq.mp3", "Dioram", "Clicker 1", 0.5),
    "toy_tennis_ball": ("https://freesound.org/people/amsaenz03/sounds/788264/", "https://cdn.freesound.org/previews/788/788264_16382061-hq.mp3", "amsaenz03", "Sports Tennis Ball Bouncing", 2.0),
    "other_treat_bag": ("https://freesound.org/people/AndersHolm/sounds/411221/", "https://cdn.freesound.org/previews/411/411221_6023964-hq.mp3", "AndersHolm", "Rustling of chips bag.wav", 1.8),
    "other_keys_jingle": ("https://freesound.org/people/jrssandoval/sounds/68139/", "https://cdn.freesound.org/previews/68/68139_908488-hq.mp3", "jrssandoval", "keys jingle.wav", 2.0),
    "other_can_opening": ("https://freesound.org/people/Fabrizio84/sounds/458384/", "https://cdn.freesound.org/previews/458/458384_2841496-hq.mp3", "Fabrizio84", "Opening a Can", 1.8),
    "other_doorbell": ("https://freesound.org/people/DanaGarcia/sounds/560182/", "https://cdn.freesound.org/previews/560/560182_12494212-hq.mp3", "DanaGarcia", "Doorbell.wav", 3.0),
    "other_door_knock": ("https://freesound.org/people/Flem0527/sounds/629987/", "https://cdn.freesound.org/previews/629/629987_12715066-hq.mp3", "Flem0527", "Knocking on Wood Door (1)", 1.2),
    "other_bird_chirp": ("https://freesound.org/people/kyles/sounds/451766/", "https://cdn.freesound.org/previews/451/451766_612689-hq.mp3", "kyles", "bird sparrow chirp int flew into warehouse roomy bg.flac", 1.8),
    "other_squirrel_chirp": ("https://freesound.org/people/burgersmoke/sounds/640993/", "https://cdn.freesound.org/previews/640/640993_392990-hq.mp3", "burgersmoke", "Ground Squirrel Second Chirp", 1.8),
    "other_mouse_squeak": ("https://freesound.org/people/semccab/sounds/154381/", "https://cdn.freesound.org/previews/154/154381_2592496-hq.mp3", "semccab", "squeak.wav", 1.4),
    "other_duck_quack": ("https://freesound.org/people/Mikes-MultiMedia/sounds/418509/", "https://cdn.freesound.org/previews/418/418509_5632532-hq.mp3", "Mikes-MultiMedia", "single quack from a duck", 1.0),
}


# ---------------------------------------------------------------- synthesis helpers

def _time(seconds: float) -> np.ndarray:
    return np.arange(int(seconds * RATE)) / RATE


def _tone(freq_hz: np.ndarray, harmonics=(1.0, 0.18, 0.05)) -> np.ndarray:
    """Phase-continuous tone following a per-sample frequency curve."""
    phase = 2 * np.pi * np.cumsum(freq_hz) / RATE
    return sum(a * np.sin((i + 1) * phase) for i, a in enumerate(harmonics))


def _envelope(n: int, attack: float = 0.015, release: float = 0.06) -> np.ndarray:
    env = np.ones(n)
    a, r = int(attack * RATE), int(release * RATE)
    env[:a] = np.linspace(0, 1, a)
    env[n - r:] = np.linspace(1, 0, r)
    return env


def _breath(n: int, rng: np.random.Generator, level: float = 0.03) -> np.ndarray:
    """A little band-limited air noise so whistles don't sound like test tones."""
    noise = rng.standard_normal(n)
    kernel = np.hanning(9)
    return level * np.convolve(noise, kernel / kernel.sum(), mode="same")


def _whistle(freq_curve: np.ndarray, rng, vibrato_hz=5.5, vibrato_depth=0.012) -> np.ndarray:
    t = np.arange(len(freq_curve)) / RATE
    freq = freq_curve * (1 + vibrato_depth * np.sin(2 * np.pi * vibrato_hz * t))
    return (_tone(freq) + _breath(len(freq), rng)) * _envelope(len(freq))


def _silence(seconds: float) -> np.ndarray:
    return np.zeros(int(seconds * RATE))


def whistle_rising(rng):
    t = _time(0.75)
    return _whistle(np.geomspace(1100, 3300, len(t)), rng)


def whistle_wolf_whistle(rng):
    up = np.geomspace(1300, 2900, int(0.22 * RATE))
    rise_fall = np.concatenate([np.geomspace(1500, 3100, int(0.18 * RATE)), np.geomspace(3100, 1150, int(0.42 * RATE))])
    return np.concatenate([_whistle(up, rng), _silence(0.09), _whistle(rise_fall, rng)])


def whistle_recall_pips(rng):
    pip = lambda s: _whistle(np.full(int(s * RATE), 2800.0), rng, vibrato_depth=0.0)
    return np.concatenate([pip(0.11), _silence(0.08), pip(0.11), _silence(0.08), pip(0.11), _silence(0.12), pip(0.32)])


def whistle_warble(rng):
    t = _time(0.9)
    return _whistle(2500 + 320 * np.sin(2 * np.pi * 22 * t), rng, vibrato_depth=0.0)


def whistle_high_pitch(rng):
    # High but still within typical phone speaker range (true dog whistles are ultrasonic).
    t = _time(0.7)
    return _whistle(np.full(len(t), 7200.0), rng, vibrato_depth=0.004)


def toy_jingle_bell(rng):
    """A shaken cat-toy bell: inharmonic partials with fast decays, struck several times."""
    out = np.zeros(int(1.1 * RATE))
    ratios = (1.0, 2.42, 3.98, 5.71)
    for strike in range(9):
        start = int((0.02 + strike * 0.095 + rng.uniform(-0.02, 0.02)) * RATE)
        base = rng.uniform(3100, 3700)
        t = _time(0.35)
        hit = sum(np.sin(2 * np.pi * base * r * t + rng.uniform(0, 6.28)) * np.exp(-t * (14 + 9 * i)) / (i + 1)
                  for i, r in enumerate(ratios))
        hit *= rng.uniform(0.55, 1.0)
        end = min(len(out), start + len(hit))
        out[start:end] += hit[: end - start]
    return out


GENERATED = {
    "whistle_rising": whistle_rising,
    "whistle_wolf_whistle": whistle_wolf_whistle,
    "whistle_recall_pips": whistle_recall_pips,
    "whistle_warble": whistle_warble,
    "whistle_high_pitch": whistle_high_pitch,
    "toy_jingle_bell": toy_jingle_bell,
}


# ---------------------------------------------------------------- processing

def _db(x: float) -> float:
    return 20 * np.log10(max(x, 1e-9))


def _resample(x: np.ndarray, src: int) -> np.ndarray:
    if src == RATE:
        return x
    positions = np.arange(int(len(x) * RATE / src)) * src / RATE
    return np.interp(positions, np.arange(len(x)), x)


def download(key: str, url: str) -> np.ndarray:
    CACHE.mkdir(parents=True, exist_ok=True)
    cached = CACHE / f"{key}.mp3"
    if not cached.exists():
        req = urllib.request.Request(url, headers={"User-Agent": "PetCamSoundBuild/1.0"})
        with urllib.request.urlopen(req, timeout=60) as resp:
            cached.write_bytes(resp.read())
    data, rate = sf.read(io.BytesIO(cached.read_bytes()), always_2d=True)
    return _resample(data.mean(axis=1), rate)


def trim(x: np.ndarray, max_seconds: float, threshold_db: float = -42.0) -> np.ndarray:
    """Cut leading/trailing near-silence (relative to the peak) and cap the length."""
    frame = int(0.01 * RATE)
    frames = len(x) // frame
    if frames == 0:
        return x
    rms = np.sqrt(np.mean(x[: frames * frame].reshape(frames, frame) ** 2, axis=1))
    loud = np.nonzero(20 * np.log10(np.maximum(rms, 1e-9)) > _db(np.abs(x).max()) + threshold_db)[0]
    if len(loud) == 0:
        return x
    start = max(0, loud[0] * frame - int(0.01 * RATE))
    end = min(len(x), (loud[-1] + 1) * frame + int(0.04 * RATE))
    return x[start:min(end, start + int(max_seconds * RATE))]


def high_pass(x: np.ndarray, cutoff_hz: float = 120.0, width_hz: float = 60.0) -> np.ndarray:
    """Remove rumble and handling noise phone speakers can't play; it would skew loudness."""
    spectrum = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(len(x), 1 / RATE)
    lo = cutoff_hz - width_hz / 2
    ramp = np.clip((freqs - lo) / width_hz, 0.0, 1.0)
    return np.fft.irfft(spectrum * (0.5 - 0.5 * np.cos(np.pi * ramp)), n=len(x))


def finish(x: np.ndarray) -> np.ndarray:
    x = high_pass(x)
    n = len(x)
    fade_in, fade_out = min(int(0.004 * RATE), n // 4), min(int(0.05 * RATE), n // 3)
    x[:fade_in] *= np.linspace(0, 1, fade_in)
    x[n - fade_out:] *= np.linspace(1, 0, fade_out)
    frame = int(0.02 * RATE)
    frames = max(1, n // frame)
    rms = np.sqrt(np.mean(x[: frames * frame].reshape(frames, frame) ** 2, axis=1)) if n >= frame else np.array([np.sqrt(np.mean(x ** 2))])
    active = rms[rms > rms.max() * 10 ** (-30 / 20)]
    gain = 10 ** ((TARGET_RMS_DB - _db(float(np.sqrt(np.mean(active ** 2))))) / 20)
    x = x * gain
    peak_limit = 10 ** (PEAK_CEILING_DB / 20)
    if np.abs(x).max() > peak_limit:
        x *= peak_limit / np.abs(x).max()
    return x.astype(np.float32)


def write(key: str, x: np.ndarray) -> None:
    sf.write(RAW / f"{key}.ogg", x, RATE, format="OGG", subtype="VORBIS")
    print(f"{key:<24} {len(x) / RATE:5.2f}s  peak {_db(float(np.abs(x).max())):6.1f} dBFS")


def display_name(key: str) -> str:
    """Same rule as the Gradle catalog generator: drop the category prefix, title-case words."""
    return " ".join(word.capitalize() for word in key.split("_")[1:])


def write_credits() -> None:
    rows = [
        f"| `{key}.ogg` | {display_name(key)} | [{title}]({page}) by {author} | CC0 1.0 |"
        for key, (page, _url, author, title, _max) in sorted(RECORDINGS.items())
    ]
    rows += [
        f"| `{key}.ogg` | {display_name(key)} | Generated by `tools/sounds/build_sounds.py` | CC0 1.0 |"
        for key in sorted(GENERATED)
    ]
    (ROOT / "docs/SOUNDS.md").write_text(
        "# Bundled sound credits\n\n"
        "Every bundled attention sound is public domain under "
        "[CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/): either a CC0 recording from "
        "Freesound (license checked on each sound's own page) or generated from scratch by "
        "`tools/sounds/build_sounds.py`. Recordings were trimmed, faded, loudness-matched and "
        "converted to mono OGG Vorbis. Rebuild them all with that script.\n\n"
        "Credit isn't required under CC0, but we're grateful to the recordists below.\n\n"
        "| File | Name in app | Source | License |\n|---|---|---|---|\n" + "\n".join(rows) + "\n",
        encoding="utf-8",
    )


def main() -> int:
    RAW.mkdir(parents=True, exist_ok=True)
    for old in RAW.iterdir():
        if old.suffix in {".wav", ".ogg", ".mp3"}:
            old.unlink()
    for key, (_page, url, _author, _title, max_s) in RECORDINGS.items():
        write(key, finish(trim(download(key, url), max_s)))
    rng = np.random.default_rng(20261215)
    for key, generate in GENERATED.items():
        write(key, finish(generate(rng)))
    write_credits()
    return 0


if __name__ == "__main__":
    sys.exit(main())
