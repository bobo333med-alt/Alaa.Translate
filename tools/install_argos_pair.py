#!/usr/bin/env python3
"""Install one Argos Translate language pair from the official package index.

Example:
  python tools/install_argos_pair.py --from-code en --to-code fr
Only run this on the machine that should host the offline model files.
"""
from __future__ import annotations

import argparse
import sys


def main() -> int:
    parser = argparse.ArgumentParser(description="Install an Argos offline language pair")
    parser.add_argument("--from-code", required=True, help="Source language code, e.g. en")
    parser.add_argument("--to-code", required=True, help="Target language code, e.g. fr")
    args = parser.parse_args()

    try:
        import argostranslate.package
    except ImportError:
        print("Missing dependency. Run: pip install -r requirements-local.txt", file=sys.stderr)
        return 2

    argostranslate.package.update_package_index()
    packages = argostranslate.package.get_available_packages()
    match = next(
        (
            package for package in packages
            if package.from_code == args.from_code and package.to_code == args.to_code
        ),
        None,
    )
    if match is None:
        print(f"No Argos package found for {args.from_code}->{args.to_code}.")
        return 3

    print(f"Downloading official Argos package: {args.from_code}->{args.to_code}")
    package_path = match.download()
    argostranslate.package.install_from_path(package_path)
    print("Installation complete. Check /local-engine/languages.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
