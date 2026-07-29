(ns clojure-blockchain.blockchain-test
  (:require [clojure.test :refer [deftest testing is]]
            [clojure-blockchain.blockchain :as bc]))

(deftest transaction-test
  (testing "builds a map with the expected keys"
    (is (= {:sender "alice" :recipient "bob" :amount 5}
           (bc/transaction "alice" "bob" 5)))))

(deftest valid-transaction?-test
  (testing "a well-formed transaction is valid"
    (is (bc/valid-transaction? {:sender "a" :recipient "b" :amount 1})))

  (testing "a non-integer amount is invalid"
    (is (not (bc/valid-transaction? {:sender "a" :recipient "b" :amount "1"}))))

  (testing "a missing key is invalid"
    (is (not (bc/valid-transaction? {:sender "a" :recipient "b"})))))

(deftest hash-string-test
  (testing "is deterministic"
    (is (= (bc/hash-string "10035") (bc/hash-string "10035"))))

  (testing "different inputs yield different hashes"
    (is (not= (bc/hash-string "a") (bc/hash-string "b"))))

  (testing "produces a 64-character hex string (SHA-256)"
    (let [h (bc/hash-string "anything")]
      (is (= 64 (count h)))
      (is (re-matches #"[0-9a-f]{64}" h)))))

(deftest hash-block-test
  (testing "is deterministic for the same block"
    (is (= (bc/hash-block bc/genesis-block)
           (bc/hash-block bc/genesis-block))))

  (testing "differs when block contents differ"
    (is (not= (bc/hash-block bc/genesis-block)
              (bc/hash-block (assoc bc/genesis-block :proof 999))))))

(deftest last-block-test
  (testing "returns the most recent block"
    (is (= bc/genesis-block (bc/last-block bc/initial-blockchain)))))

(deftest new-transaction-test
  (let [tx (bc/transaction "alice" "bob" 5)
        [idx blockchain'] (bc/new-transaction tx bc/initial-blockchain)]

    (testing "returns the index of the block that will hold the transaction"
      ;; genesis is index 1, so the next block is index 2
      (is (= 2 idx)))

    (testing "appends the transaction to the pending list"
      (is (= [tx] (:pendingTransactions blockchain'))))

    (testing "does not modify the chain"
      (is (= (:chain bc/initial-blockchain) (:chain blockchain'))))

    (testing "does not change the input blockchain"
      (is (= [] (:pendingTransactions bc/initial-blockchain))))))

(deftest valid-proof?-test
  (testing "a known valid proof for last-proof 100 passes"
    ;; 35293 is the first integer p where sha256("100" + p) starts with "0000"
    (is (bc/valid-proof? 100 35293)))

  (testing "an invalid proof fails"
    (is (not (bc/valid-proof? 100 0)))))

(deftest proof-of-work-test
  (let [proof (bc/proof-of-work 100)]

    (testing "finds the first valid proof for last-proof 100"
      (is (= 35293 proof)))

    (testing "the result is itself a valid proof"
      (is (bc/valid-proof? 100 proof)))))

(deftest new-block-test
  (let [tx (bc/transaction "alice" "bob" 5)
        state (update bc/initial-blockchain :pendingTransactions conj tx)
        [block blockchain'] (bc/new-block "2026-07-29T00:00:00Z" 35293 state)]

    (testing "the new block has the next index"
      (is (= 2 (:index block))))

    (testing "the new block carries the pending transactions"
      (is (= [tx] (:transactions block))))

    (testing "the new block uses the injected timestamp and proof"
      (is (= "2026-07-29T00:00:00Z" (:timestamp block)))
      (is (= 35293 (:proof block))))

    (testing "previousHash is the hash of the prior last block"
      (is (= (bc/hash-block bc/genesis-block) (:previousHash block))))

    (testing "the block is appended to the chain"
      (is (= 2 (count (:chain blockchain'))))
      (is (= block (bc/last-block blockchain'))))

    (testing "pending transactions are cleared"
      (is (= [] (:pendingTransactions blockchain'))))))

(deftest chain-linkage-test
  (testing "each mined block links to the hash of its predecessor"
    (let [tx (bc/transaction "alice" "bob" 5)
          [_ s1] (bc/new-transaction tx bc/initial-blockchain)
          proof (bc/proof-of-work (:proof (bc/last-block s1)))
          [block _] (bc/new-block "2026-07-29T00:00:00Z" proof s1)]
      (is (= (bc/hash-block bc/genesis-block) (:previousHash block))))))
