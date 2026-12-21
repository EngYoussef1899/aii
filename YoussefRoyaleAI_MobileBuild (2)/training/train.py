
from pathlib import Path
import argparse
import yaml
from ultralytics import YOLO

IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png", ".webp")


def validate_dataset(dataset_dir):
    dataset_dir = Path(dataset_dir).resolve()
    config_file = dataset_dir / "data.yaml"

    if not config_file.exists():
        raise FileNotFoundError(
            f"data.yaml غير موجود: {config_file}"
        )

    with config_file.open("r", encoding="utf-8") as file:
        config = yaml.safe_load(file)

    names = config.get("names")

    if not isinstance(names, (list, dict)) or not names:
        raise ValueError("أسماء الفئات في data.yaml غير صحيحة.")

    class_count = len(names)

    if config.get("nc", class_count) != class_count:
        raise ValueError("عدد الفئات nc لا يطابق names.")

    dataset_root = Path(config.get("path", dataset_dir))
    if not dataset_root.is_absolute():
        dataset_root = (dataset_dir / dataset_root).resolve()

    for split in ("train", "val"):
        split_path = config.get(split)

        if not split_path:
            raise ValueError(f"المسار {split} غير موجود.")

        image_dir = Path(split_path)
        if not image_dir.is_absolute():
            image_dir = dataset_root / image_dir

        if not image_dir.exists():
            raise FileNotFoundError(
                f"مجلد الصور غير موجود: {image_dir}"
            )

        images = [
            p for p in image_dir.iterdir()
            if p.is_file()
            and p.suffix.lower() in IMAGE_EXTENSIONS
        ]

        if not images:
            raise ValueError(f"لا توجد صور في: {image_dir}")

        labels_dir = image_dir.parent / "labels"

        if not labels_dir.exists():
            raise FileNotFoundError(
                f"مجلد التسميات غير موجود: {labels_dir}"
            )

        labeled_count = sum(
            1 for image in images
            if (labels_dir / f"{image.stem}.txt").exists()
        )

        if labeled_count == 0:
            raise ValueError(
                f"لا توجد تسميات للصور في: {labels_dir}"
            )

        print(
            f"{split}: {len(images)} صورة، "
            f"{labeled_count} صورة لها تسميات"
        )

    print(f"عدد الفئات: {class_count}")
    return config_file


def train_model(dataset_dir, model_name, epochs, image_size):
    config_file = validate_dataset(dataset_dir)

    training_dir = Path(__file__).resolve().parent

    output_dir = (
        training_dir / "runs" / "clash_royale"
    ).resolve()

    print(f"مسار حفظ التدريب: {output_dir}")

    model = YOLO(model_name)

    model.train(
        data=str(config_file),
        epochs=epochs,
        imgsz=image_size,
        batch=8,
        workers=2,
        patience=15,
        pretrained=True,
        project=str(output_dir),
        name="youssef_royale_ai",
        exist_ok=True,
        device="cpu",
        save=True
    )

    weights_dir = (
        output_dir / "youssef_royale_ai" / "weights"
    )

    best_model = weights_dir / "best.pt"
    last_model = weights_dir / "last.pt"

    if not best_model.exists():
        raise FileNotFoundError(
            f"لم يتم العثور على best.pt: {best_model}"
        )

    if not last_model.exists():
        raise FileNotFoundError(
            f"لم يتم العثور على last.pt: {last_model}"
        )

    print("اكتمل التدريب بنجاح.")
    print(f"BEST MODEL: {best_model}")
    print(f"LAST MODEL: {last_model}")
    print(f"حجم best.pt: {best_model.stat().st_size} bytes")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(
        description="Youssef Royale AI Trainer"
    )

    parser.add_argument(
        "--dataset",
        default="prepared_dataset"
    )

    parser.add_argument(
        "--model",
        default="yolo11n.pt"
    )

    parser.add_argument(
        "--epochs",
        type=int,
        default=50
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
