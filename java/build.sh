#!/bin/bash
# Build script for TriplyDB Java uploader

set -e

echo "Building TriplyDB Java Uploader..."

# Check if Maven is installed
if ! command -v mvn &> /dev/null; then
    echo "Error: Maven is not installed."
    echo "Please install Maven 3.6 or higher:"
    echo "  Ubuntu/Debian: sudo apt install maven"
    echo "  macOS: brew install maven"
    echo "  Or download from: https://maven.apache.org/download.cgi"
    exit 1
fi

# Check Maven version
MVN_VERSION=$(mvn -version | head -n 1 | awk '{print $3}')
echo "Using Maven version: $MVN_VERSION"

# Check if Java is installed
if ! command -v java &> /dev/null; then
    echo "Error: Java is not installed."
    echo "Please install Java 11 or higher:"
    echo "  Ubuntu/Debian: sudo apt install openjdk-11-jdk"
    echo "  macOS: brew install openjdk@11"
    exit 1
fi

# Check Java version
JAVA_VERSION=$(java -version 2>&1 | head -n 1 | awk -F '"' '{print $2}' | awk -F '.' '{print $1}')
echo "Using Java version: $(java -version 2>&1 | head -n 1)"

if [ "$JAVA_VERSION" -lt 11 ]; then
    echo "Warning: Java 11 or higher is recommended (found Java $JAVA_VERSION)"
fi

# Clean and build
echo ""
echo "Cleaning previous build..."
mvn clean

echo ""
echo "Compiling and packaging..."
mvn package -DskipTests

echo ""
echo "✓ Build complete!"
echo ""
echo "The executable JAR is located at: target/triplydb-uploader-1.0.0.jar"
echo ""
echo "To use the uploader:"
echo "  java -jar target/triplydb-uploader-1.0.0.jar \\"
echo "    --file path/to/data.ttl \\"
echo "    --account your-account \\"
echo "    --dataset your-dataset \\"
echo "    --token YOUR_API_TOKEN"
