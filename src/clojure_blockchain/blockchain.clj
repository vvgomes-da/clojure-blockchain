(ns clojure-blockchain.blockchain
  "Pure blockchain domain logic. No I/O, no shared state"
  (:require [cheshire.core :as json]
            [clojure.spec.alpha :as s]
            [clojure.string :as str])
  (:import (java.security MessageDigest)))

;; Transaction schema
(s/def ::sender string?)
(s/def ::recipient string?)
(s/def ::amount int?)
(s/def ::transaction
  (s/keys :req-un [::sender ::recipient ::amount]))

;; Block schema
(s/def ::index nat-int?)
(s/def ::timestamp string?)
(s/def ::transactions (s/coll-of ::transaction :kind vector?))
(s/def ::previousHash (s/nilable string?))   ; nil for the genesis block
(s/def ::proof nat-int?)
(s/def ::block
  (s/keys :req-un [::index ::timestamp ::transactions ::previousHash ::proof]))

;; Blockchain schema
(s/def ::chain (s/coll-of ::block :kind vector?))
(s/def ::pendingTransactions (s/coll-of ::transaction :kind vector?))
(s/def ::blockchain
  (s/keys :req-un [::chain ::pendingTransactions]))

(defn valid-transaction?
  "True when `tx` conforms to the transaction spec."
  [tx]
  (s/valid? ::transaction tx))

(defn transaction
  "Build a transaction map."
  [sender recipient amount]
  {:sender sender :recipient recipient :amount amount})

(defn- sha256-hex
  "SHA-256 of a string, rendered as a lowercase hex string.
   Uses the JVM's built-in MessageDigest (no external crypto dependency)."
  [^String s]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes s "UTF-8"))]
    (apply str (map #(format "%02x" %) digest))))

(defn hash-block
  "Deterministic SHA-256 hex of a block. The block is serialized to JSON first"
  [block]
  (sha256-hex (json/generate-string block)))

(defn hash-string
  "SHA-256 hex of an arbitrary string"
  [s]
  (sha256-hex s))

(defn last-block
  "The most recent block in the chain"
  [blockchain]
  (peek (:chain blockchain)))

(defn new-transaction
  "Queue a transaction. Returns a tuple [index blockchain'] where `index` is the
   index of the block that will hold this transaction (next block after the last
   one)"
  [tx blockchain]
  (let [blockchain' (update blockchain :pendingTransactions conj tx)
        idx (inc (:index (last-block blockchain)))]
    [idx blockchain']))

(defn valid-proof?
  "True when SHA-256 of (str last-proof proof) begins with \"0000\""
  [last-proof proof]
  (-> (str last-proof proof)
      hash-string
      (str/starts-with? "0000")))

(defn proof-of-work
  "Find the smallest proof p (from 0 upward) such that (valid-proof? last-proof p)"
  [last-proof]
  (first (filter #(valid-proof? last-proof %) (range))))

(defn new-block
  "Forge a new block from the pending transactions and append it to the chain,
   clearing the pending list. Returns a tuple [block blockchain']"
  [timestamp proof blockchain]
  (let [block {:index (inc (count (:chain blockchain)))
               :timestamp timestamp
               :transactions (:pendingTransactions blockchain)
               :previousHash (hash-block (last-block blockchain))
               :proof proof}
        blockchain' (-> blockchain
                        (update :chain conj block)
                        (assoc :pendingTransactions []))]
    [block blockchain']))

(def genesis-block
  "The hardcoded first block. It has no predecessor,
   represented as nil (serialized to JSON null)"
  {:index 1
   :timestamp "2026-07-28T00:00:00Z"
   :transactions []
   :previousHash nil
   :proof 100})

(def initial-blockchain
  "A fresh blockchain containing only the genesis block."
  {:chain [genesis-block]
   :pendingTransactions []})
