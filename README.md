# TriplyDB File Upload Examples

Reference implementations for uploading files to [TriplyDB](https://triplydb.com) using the [TUS resumable upload protocol](https://tus.io/).

## Implementations

| Language | Status | Directory |
|----------|--------|-----------|
| [Java](./java/) | Reference only (TUS library compatibility issue) | `java/` |
| [Python](./python/) | Fully working | `python/` |

## Workflow

Both implementations follow the same 4-step upload workflow:

1. **Create Job** -- `POST /datasets/{account}/{dataset}/jobs`
2. **Upload File** -- TUS protocol upload to `{jobUrl}/add` (5MB chunks)
3. **Start Job** -- `POST {jobUrl}/start`
4. **Poll Status** -- Exponential backoff until `finished`, `canceled`, or `error`

## CLI Parameters

Both implementations accept the same CLI arguments:

| Parameter | Required | Description |
|-----------|----------|-------------|
| `--file` | Yes | Path to the file to upload |
| `--account` | Yes | TriplyDB account name |
| `--dataset` | Yes | TriplyDB dataset name |
| `--token` | Yes | TriplyDB API token |
| `--api-url` | No | API URL (default: `https://api.triplydb.com`) |
| `--default-graph` | No | Default graph name for imported triples |
| `--overwrite-all` | No | Overwrite all existing graphs in the dataset |
| `--merge-graphs` | No | Merge data into existing graphs |

## Quick Start

### Python

```bash
cd python
./build.sh
./upload.sh --file data.ttl --account myaccount --dataset mydataset --token YOUR_TOKEN
```

### Java

```bash
cd java
./build.sh
./upload.sh --file data.ttl --account myaccount --dataset mydataset --token YOUR_TOKEN
```

## See Also

- [TUS Protocol](https://tus.io/) -- Resumable upload specification
- [TriplyDB OpenAPI specification](https://api.triplydb.com/api-docs)
- [TriplyDB API Documentation](https://triplydb.com/docs/triply-api)
