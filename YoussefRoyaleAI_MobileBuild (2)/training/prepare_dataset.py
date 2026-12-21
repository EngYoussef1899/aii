
from pathlib import Path
import urllib.request
import zipfile
import yaml
import shutil

ROOT = Path(__file__).resolve().parent
ZIP_FILE = ROOT / "clash_dataset.zip"
EXTRACT_DIR = ROOT / "roboflow_source"
OUTPUT = ROOT / "prepared_dataset"

DOWNLOAD_URL = (
    "https://github.com/EngYoussef1899/aii/releases/download/"
    "dataset-v1/Clash.Royal.Units.v3i.yolov8.zip"
)

SPLITS = ["train", "valid", "test"]
IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".webp"}


def download_dataset():
    if not ZIP_FILE.exists():
        print("Downloading dataset...")
        urllib.request.urlretrieve(DOWNLOAD_URL, ZIP_FILE)

    print("Dataset ZIP is ready.")


def extract_dataset():
    if EXTRACT_DIR.exists():
        shutil.rmtree(EXTRACT_DIR)

    EXTRACT_DIR.mkdir(parents=True, exist_ok=True)

    print("Extracting dataset...")

    with zipfile.ZipFile(ZIP_FILE, "r") as archive:
        base = EXTRACT_DIR.resolve()

        for member in archive.infolist():
            target = (EXTRACT_DIR / member.filename).resolve()

            if not target.is_relative_to(base):
                raise ValueError("Unsafe path inside ZIP archive.")

        archive.extractall(EXTRACT_DIR)

    print("Extraction completed.")


def find_dataset_root():
    configs = list(EXTRACT_DIR.rglob("data.yaml"))

    for config in configs:
        root = config.parent

        if all(
            (root / split / "images").is_dir()
            and (root / split / "labels").is_dir()
            for split in SPLITS
        ):
            return root, config

    raise FileNotFoundError(
        "لم أجد train/valid/test مع الصور والتسميات داخل ZIP."
    )


def convert_label_file(source, destination):
    converted = []

    for line_number, line in enumerate(
        source.read_text(encoding="utf-8").splitlines(), 1
    ):
        parts = line.split()

        if not parts:
            continue

        try:
            class_id = int(parts[0])
            values = [float(x) for x in parts[1:]]
        except ValueError:
            raise ValueError(
                f"Invalid label: {source.name}, line {line_number}"
            )

        if len(values) == 4:
            xc, yc, width, height = values

        elif len(values) >= 6 and len(values) % 2 == 0:
            xs = values[0::2]
            ys = values[1::2]

            x1, x2 = min(xs), max(xs)
            y1, y2 = min(ys), max(ys)

            xc = (x1 + x2) / 2
            yc = (y1 + y2) / 2
            width = x2 - x1
            height = y2 - y1

        else:
            raise ValueError(
                f"Unsupported annotation: {source.name}, "
                f"line {line_number}"
            )

        converted.append(
            f"{class_id} {xc:.6f} {yc:.6f} "
            f"{width:.6f} {height:.6f}"
        )

    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_text(
        "\n".join(converted) + ("\n" if converted else ""),
        encoding="utf-8"
    )


def main():
    download_dataset()
    extract_dataset()

    source_root, config_file = find_dataset_root()

    with config_file.open("r", encoding="utf-8") as file:
        settings = yaml.safe_load(file)

    names = settings["names"]

    if isinstance(names, dict):
        names = [
            names[key] for key in sorted(names, key=lambda x: int(x))
        ]

    if OUTPUT.exists():
        shutil.rmtree(OUTPUT)

    OUTPUT.mkdir(parents=True)

    for split in SPLITS:
        image_dir = source_root / split / "images"
        label_dir = source_root / split / "labels"

        out_images = OUTPUT / split / "images"
        out_labels = OUTPUT / split / "labels"

        out_images.mkdir(parents=True)
        out_labels.mkdir(parents=True)

        image_count = 0
        label_count = 0

        for image in image_dir.iterdir():
            if not image.is_file():
                continue

            if image.suffix.lower() not in IMAGE_EXTENSIONS:
                continue

            shutil.copy2(image, out_images / image.name)
            image_count += 1

            label = label_dir / (image.stem + ".txt")

            if label.exists():
                convert_label_file(
                    label,
                    out_labels / label.name
                )
                label_count += 1

        if image_count == 0 or label_count == 0:
            raise ValueError(
                f"بيانات {split} غير مكتملة: "
                f"{image_count} صور، {label_count} تسميات"
            )

        print(
            f"{split}: {image_count} images, "
            f"{label_count} labels"
        )

    output_yaml = {
        "path": str(OUTPUT.resolve()),
        "train": "train/images",
        "val": "valid/images",
        "test": "test/images",
        "nc": len(names),
        "names": names
    }

    with (OUTPUT / "data.yaml").open("w", encoding="utf-8") as file:
        yaml.safe_dump(
            output_yaml,
            file,
            sort_keys=False,
            allow_unicode=True
        )

    print("Dataset preparation completed successfully.")


if __name__ == "__main__":
    main()
