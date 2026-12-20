
from pathlib import Path
import argparse
import yaml
from ultralytics import YOLO


def validate_dataset(dataset_dir):
    dataset_dir = Path(dataset_dir).resolve()

    images_dir = dataset_dir / "images"
    labels_dir = dataset_dir / "labels"
    config_file = dataset_dir / "data.yaml"

    if not images_dir.exists():
        raise FileNotFoundError(f"Images folder missing: {images_dir}")

    if not labels_dir.exists():
        raise FileNotFoundError(f"Labels folder missing: {labels_dir}")

    if not config_file.exists():
        raise FileNotFoundError(f"data.yaml missing: {config_file}")

    image_files = []
    for extension in ("*.jpg", "*.jpeg", "*.png", "*.webp"):
        image_files.extend(images_dir.glob(extension))

    if not image_files:
        raise ValueError("No training images found.")

    valid_images = []

    for image in image_files:
        label = labels_dir / f"{image.stem}.txt"

        if not label.exists():
            print(f"WARNING: Missing label: {label.name}")
            continue

        if label.stat().st_size == 0:
            print(f"WARNING: Empty label: {label.name}")
            continue

        valid_images.append(image)

    if not valid_images:
        raise ValueError(
            "No labeled images found. Add YOLO bounding boxes first."
        )

    with config_file.open("r", encoding="utf-8") as file:
        config = yaml.safe_load(file)

    if not isinstance(config.get("names"), dict):
        raise ValueError("data.yaml must contain class names.")

    print(f"Images ready: {len(valid_images)}")
    print(f"Classes configured: {len(config['names'])}")

    return dataset_dir, config_file


def train_model(dataset_dir, model_name, epochs, image_size):
    dataset_dir, config_file = validate_dataset(dataset_dir)

    model = YOLO(model_name)

    results = model.train(
        data=str(config_file),
        epochs=epochs,
        imgsz=image_size,
        batch=8,
        project="runs/clash_royale",
        name="youssef_royale_ai",
        exist_ok=True,
        workers=2,
        patience=20,
        pretrained=True
    )

    print("Training finished.")
    print("Check the runs/clash_royale folder for results.")

    return results


if __name__ == "__main__":
    parser = argparse.ArgumentParser(
        description="Youssef Royale AI YOLO Trainer"
    )

    parser.add_argument(
        "--dataset",
        default="dataset"
    )

    parser.add_argument(
        "--model",
        default="yolo26n.pt"
    )

    parser.add_argument(
        "--epochs",
        type=int,
        default=100
    )

    parser.add_argument(
        "--imgsz",
        type=int,
        default=640
    )

    args = parser.parse_args()

    train_model(
        args.dataset,
        args.model,
        args.epochs,
        args.imgsz
    )
