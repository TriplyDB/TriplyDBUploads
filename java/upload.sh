#!/bin/bash
# Wrapper script for easy usage of the TriplyDB uploader

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
JAR_PATH="$SCRIPT_DIR/target/triplydb-uploader-1.0.0.jar"

# Check if JAR exists
if [ ! -f "$JAR_PATH" ]; then
    echo "Error: JAR file not found at $JAR_PATH"
    echo "Please run './build.sh' first to compile the project."
    exit 1
fi

# Check if Java is available
if ! command -v java &> /dev/null; then
    echo "Error: Java is not installed."
    echo "Please install Java 11 or higher."
    exit 1
fi

# Run the uploader
java -jar "$JAR_PATH" "$@"
