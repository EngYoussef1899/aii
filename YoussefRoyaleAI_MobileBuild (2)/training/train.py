
from pathlib import Path
import argparse
import yaml
from ultralytics import YOLO

IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png", ".webp")


def validate_dataset(dataset_dir):
    dataset_dir = Path(dataset_dir).resolve()
    config_file = dataset_dir / "data.yaml"

    if not config_file.exists():
        raise FileNotFoundError(f"data.yaml missing: {config_file}")

    with config_file.open("r", encoding="utf-8") as f:
        config = yaml.safe_load(f)

    names = config.get("names")
    if not isinstance(names, (list, dict)) or not names:
        raise ValueError("Invalid class names in data.yaml")

    if config.get("nc", len(names)) != len(names):
        raise ValueError("Class count does not match names")

    root = Path(config.get("path", dataset_dir))
    if not root.is_absolute():
        root = (dataset_dir / root).resolve()

    for split in ("train", "val"):
        split_path = config.get(split)
        if not split_path:
            raise ValueError(f"Missing {split} path in data.yaml")

        image_dir = Path(split_path)
        if not image_dir.is_absolute():
            image_dir = root / image_dir

        if not image_dir.exists():
            raise FileNotFoundError(f"Missing images: {image_dir}")

        images = [
            p for p in image_dir.iterdir()
            if p.is_file() and p.suffix.lower() in IMAGE_EXTENSIONS
        ]

        labels_dir = image_dir.parent / "labels"
        if not images or not labels_dir.exists():
            raise ValueError(f"Images or labels missing for {split}")

        labeled = sum(
            1 for p in images
            if (labels_dir / f"{p.stem}.txt").exists()
        )

        if labeled == 0:
            raise ValueError(f"No labels found for {split}")

        print(f"{split}: {len(images)} images, {labeled} labeled")

    print(f"Classes: {len(names)}")
    return config_file


def train_model(dataset_dir, model_name, epochs, image_size):
    config_file = validate_dataset(dataset_dir)

    training_dir = Path(__file__).resolve().parent
    output_dir = (
        training_dir / "runs" / "clash_royale"
    ).resolve()

    print(f"Output directory: {output_dir}")

    model = YOLO(model_name)

    model.train(
        data=str(config_file),
        epochs=epochs,
        imgsz=image_size,
        batch=8,
        workers=2,
        patience=5,
        pretrained=True,
        project=str(output_dir),
        name="youssef_royale_ai",
        exist_ok=True,
        device="cpu",
        save=True,
        plots=False
    )

    weights = output_dir / "youssef_royale_ai" / "weights"
    best = weights / "best.pt"
    last = weights / "last.pt"

    if not best.exists() or not last.exists():
        raise FileNotFoundError("best.pt or last.pt was not created")

    print("Training completed.")
    print(f"BEST MODEL: {best}")
    print(f"LAST MODEL: {last}")
    print(f"BEST SIZE: {best.stat().st_size} bytes")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()

    parser.add_argument("--dataset", default="prepared_dataset")
    parser.add_argument("--model", default="yolo11n.pt")
    parser.add_argument("--epochs", type=int, default=15)
    parser.add_argument("--imgsz", type=int, default=416)

    args = parser.parse_args()

    train_model(
        args.dataset,
        args.model,
        args.epochs,
        args.imgsz
    )
