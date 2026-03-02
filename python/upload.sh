#!/bin/bash
# Wrapper script for easy usage of the TriplyDB uploader

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"

# Check if virtual environment exists
if [ ! -d "$SCRIPT_DIR/venv" ]; then
    echo "Error: Virtual environment not found."
    echo "Please run './build.sh' first to set up the environment."
    exit 1
fi

# Check if Python is available
if ! command -v python3 &> /dev/null; then
    echo "Error: Python 3 is not installed."
    echo "Please install Python 3.8 or higher."
    exit 1
fi

# Run the uploader using the virtual environment's Python
"$SCRIPT_DIR/venv/bin/python" "$SCRIPT_DIR/upload_file.py" "$@"
