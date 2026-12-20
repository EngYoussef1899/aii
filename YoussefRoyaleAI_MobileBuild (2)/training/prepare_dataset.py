
from pathlib import Path
import yaml
import shutil

ROOT = Path(__file__).resolve().parent
DATASET = ROOT / "dataset"
OUTPUT = ROOT / "prepared_dataset"

SPLITS = ["train", "valid", "test"]

def convert_label_file(source, destination):
    converted = []

    for line in source.read_text().splitlines():
        parts = line.split()

        if not parts:
            continue

        # YOLO detection: class + x_center + y_center + width + height
        if len(parts) == 5:
            converted.append(" ".join(parts))
            continue

        # YOLO segmentation: class + polygon points
        if len(parts) > 5 and (len(parts) - 1) % 2 == 0:
            values = [float(x) for x in parts[1:]]
            xs = values[0::2]
            ys = values[1::2]

            x1, x2 = min(xs), max(xs)
            y1, y2 = min(ys), max(ys)

            xc = (x1 + x2) / 2
            yc = (y1 + y2) / 2
            width = x2 - x1
            height = y2 - y1

            converted.append(
                f"{parts[0]} {xc:.6f} {yc:.6f} "
                f"{width:.6f} {height:.6f}"
            )

    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_text(
        "\n".join(converted) + ("\n" if converted else "")
    )

def main():
    config = DATASET / "data.yaml"

    if not config.exists():
        raise FileNotFoundError("dataset/data.yaml غير موجود")

    settings = yaml.safe_load(config.read_text())
    names = settings["names"]

    if isinstance(names, dict):
        names = [names[i] for i in sorted(names)]

    OUTPUT.mkdir(exist_ok=True)

    for split in SPLITS:
        image_dir = DATASET / split / "images"
        label_dir = DATASET / split / "labels"

        if not image_dir.exists() or not label_dir.exists():
            raise FileNotFoundError(f"مجلدات {split} غير مكتملة")

        out_images = OUTPUT / split / "images"
        out_labels = OUTPUT / split / "labels"

        out_images.mkdir(parents=True, exist_ok=True)

        for image in image_dir.iterdir():
            if image.is_file():
                shutil.copy2(image, out_images / image.name)

                label = label_dir / (image.stem + ".txt")
                if label.exists():
                    convert_label_file(
                        label,
                        out_labels / label.name
                    )

    output_yaml = {
        "path": str(OUTPUT.resolve()),
        "train": "train/images",
        "val": "valid/images",
        "test": "test/images",
        "nc": len(names),
        "names": names
    }

    (OUTPUT / "data.yaml").write_text(
        yaml.safe_dump(output_yaml, sort_keys=False)
    )

    print("Dataset preparation completed.")

if __name__ == "__main__":
    main()
