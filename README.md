# Clojure Blockchain

A minimal blockchain implemented as an HTTP API in idiomatic Clojure, using
[Pedestal](http://pedestal.io/).

> [!Note]
>
> This project is based on the original Haskell version -> [`haskell-blockchain`](https://github.com/vvgomes-da/haskell-blockchain)

## What it does

- **Blocks** are chained, each referencing the SHA-256 hash of the previous block
  (`:previousHash`). The genesis block has no predecessor (`nil` / JSON `null`).
- **Transactions** are queued as pending and bundled into the next mined block.
- **Mining** uses a simple Proof-of-Work: find a `proof` such that the SHA-256 of
  `(str last-proof proof)` starts with `"0000"`. Mining also mints a **reward**
  transaction (`:sender "0"`) paid to the node.
- **State** (the chain + pending transactions) is held in a single `atom` and shared
  across requests. It resets when the process restarts.

### Design: pure core, side-effecting edge

The code separates concerns the same way the Haskell version does:

- `clojure-blockchain.blockchain` — **pure** domain logic. Data is plain maps;
  every function is a pure transform (no I/O, no shared state).
- `clojure-blockchain.core` — the **HTTP edge**. Owns the `atom`, wires Pedestal
  routes, and does `swap!` to apply the pure transforms atomically.


| Concept            | Haskell                       | Clojure                         |
|--------------------|-------------------------------|---------------------------------|
| Data model         | records (`data`)              | plain maps                      |
| Shared state       | `IORef` + `atomicModifyIORef'`| `atom` + `swap!`                |
| JSON               | aeson                         | cheshire                        |
| SHA-256            | `Data.Digest.Pure.SHA`        | `java.security.MessageDigest`   |
| Web framework      | Scotty                        | Pedestal                        |
| Timestamp          | `Data.Time` ISO-8601          | `java.time.Instant`             |


## API


| Method | Path             | Description                                                        |
|--------|------------------|--------------------------------------------------------------------|
| GET    | `/chain`         | Return the full chain of blocks.                                   |
| POST   | `/transactions`  | Queue a transaction; returns the index of the block that will contain it. |
| POST   | `/mine`          | Run Proof-of-Work, forge a new block (pending + reward), return it. |

The server listens on **port 4000**.

## Running

### Option 1: Local (Leiningen)

Requires Leiningen and a JVM.

```sh
lein run
```

The server starts on `http://localhost:4000` and blocks; stop it with `Ctrl-C`.

### Option 2: Docker

Multi-stage build (Leiningen uberjar in the build stage, slim JRE at runtime,
running as a non-root user):

```sh
# Build the image
docker build -t clojure-blockchain:v1 .

# Run it, mapping port 4000
docker run --rm -p 4000:4000 clojure-blockchain:v1
```

The build produces a self-contained uberjar (app + dependencies + Clojure),
which the runtime stage runs with `java -jar`.


## Testing with curl

With the server running, in another terminal:

### 1. Inspect the chain (genesis block only)

```sh
curl -s localhost:4000/chain
```

```json
[{"index":1,"timestamp":"2026-07-28T00:00:00Z","transactions":[],"previousHash":null,"proof":100}]
```

### 2. Queue a transaction

```sh
curl -s -X POST localhost:4000/transactions \
  -H 'Content-Type: application/json' \
  -d '{"sender":"alice","recipient":"bob","amount":5}'
```

```json
{"index":2}
```

### 3. Mine a block

```sh
curl -s -X POST localhost:4000/mine
```

```json
{"index":2,
 "timestamp":"2026-07-29T13:34:11.755415Z",
 "transactions":[{"sender":"alice","recipient":"bob","amount":5},
                 {"sender":"0","recipient":"node","amount":1}],
 "previousHash":"49f849af7c2d7a6efb208c66828c49461ad2bb9badc207e18c8eb5e0062676ec",
 "proof":35293}
```

### 4. Inspect the chain again (two linked blocks)

```sh
curl -s localhost:4000/chain
```

## Notes / known limitations

- Single node, in-memory state only (no persistence, no peer-to-peer consensus).
- The mining reward recipient is a hardcoded `"node"` identifier.
- Intended as a learning exercise, not for production use.
