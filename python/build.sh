#!/bin/bash
# Setup script for TriplyDB Python uploader

set -e

echo "Setting up Python virtual environment..."

# Create virtual environment (recreate if broken)
if [ -d "venv" ] && ! venv/bin/pip --version &>/dev/null; then
    echo "Existing virtual environment is broken, recreating..."
    rm -rf venv
fi

if [ ! -d "venv" ]; then
    python3 -m venv venv
    echo "✓ Virtual environment created"
else
    echo "✓ Virtual environment already exists"
fi

# Install dependencies using the venv's pip directly
echo "Installing dependencies..."
venv/bin/pip install --upgrade pip
venv/bin/pip install -r requirements.txt

echo ""
echo "✓ Setup complete!"
echo ""
echo "To use the uploader:"
echo "  1. Activate the virtual environment: source venv/bin/activate"
echo "  2. Run the script: python upload_file.py --help"
echo "  3. Deactivate when done: deactivate"
