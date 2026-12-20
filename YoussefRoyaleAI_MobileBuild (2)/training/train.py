
from pathlib import Path
import json
import argparse

def validate_dataset(dataset_path):
    path = Path(dataset_path)

    if not path.exists():
        raise FileNotFoundError(
            f"Dataset not found: {path}"
        )

    labels = []

    with path.open("r", encoding="utf-8") as file:
        for line_number, line in enumerate(file, 1):
            if not line.strip():
                continue

            item = json.loads(line)

            image = Path(item["image"])
            if not image.is_absolute():
                image = path.parent / image

            if not image.exists():
                raise FileNotFoundError(
                    f"Missing image at line {line_number}: {image}"
                )

            labels.append(item)

    if not labels:
        raise ValueError("Dataset contains no labeled images.")

    print(f"Dataset validated: {len(labels)} annotations")
    print("No model has been trained yet.")

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument(
        "--dataset",
        default="training_dataset.jsonl"
    )
    args = parser.parse_args()

    validate_dataset(args.dataset)

