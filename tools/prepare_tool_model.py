"""Fetch the optional Google MobileNet V1 classifier. Never send data from the headset."""
import argparse
import hashlib
import io
from pathlib import Path
import urllib.request
import zipfile

URL = "https://storage.googleapis.com/download.tensorflow.org/models/tflite/mobilenet_v1_1.0_224_quant_and_labels.zip"
ARCHIVE = "2f8054076cf655e1a73778a49bd8fd0306d32b290b7e576dda9574f00f186c0f"
MODEL = "ecc3a67c47c5a609ec35f6a58a7d97532834e43df4cb7d3f1204a8164b7d20dd"
OUTPUT = Path(__file__).resolve().parents[1] / "app/src/main/assets/tools_mobilenet.tflite"


def prepare(data):
    if hashlib.sha256(data).hexdigest() != ARCHIVE:
        raise ValueError("Unexpected classifier archive digest")
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        labels = archive.read("labels_mobilenet_quant_v1_224.txt").decode().splitlines()
        model = archive.read("mobilenet_v1_1.0_224_quant.tflite")
    if labels[463] != "broom" or labels[883] != "vacuum" or len(labels) != 1001:
        raise ValueError("Unexpected label order")
    if hashlib.sha256(model).hexdigest() != MODEL or model[4:8] != b"TFL3":
        raise ValueError("Unexpected classifier contents")
    OUTPUT.write_bytes(model)
    print("Verified Google MobileNet V1, installed", OUTPUT.name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--archive", type=Path, help="Use an existing official zip for an offline build")
    args = parser.parse_args()
    if args.archive:
        prepare(args.archive.read_bytes())
    else:
        with urllib.request.urlopen(URL, timeout=45) as stream:
            prepare(stream.read(6000000))
