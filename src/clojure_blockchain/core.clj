(ns clojure-blockchain.core
  "HTTP layer: a Pedestal service exposing the blockchain as a REST API.

   This is the side-effecting edge of the application. It owns the shared,
   mutable state (an atom holding the blockchain) and defers all domain logic
   to the pure `clojure-blockchain.blockchain` namespace"
  (:require [clojure-blockchain.blockchain :as bc]
            [clojure.spec.alpha :as s]
            [cheshire.core :as json]
            [io.pedestal.http :as http]
            [io.pedestal.http.route :as route]
            [io.pedestal.http.body-params :as body-params])
  (:import (java.time Instant))
  (:gen-class))

;; State
(defonce blockchain-state
  (atom bc/initial-blockchain))

(defn- json-response
  "Build a JSON response (default status 200) from a Clojure value."
  ([body] (json-response 200 body))
  ([status body]
   {:status status
    :headers {"Content-Type" "application/json"}
    :body (json/generate-string body)}))

(defn get-chain
  "GET /chain -> the full chain of blocks."
  [_request]
  (json-response (:chain @blockchain-state)))

(defn post-transaction
  "POST /transactions -> queue a transaction; return the index of the block
   that will contain it.

   The request body is validated against the `::bc/transaction` spec; malformed
   input yields a 400."
  [{{:keys [sender recipient amount]} :json-params}]
  (let [tx (bc/transaction sender recipient amount)]
    (println (str ">>>" (vals tx)))
    (if-not (bc/valid-transaction? tx)
      (json-response 400 {:error "invalid transaction"
                          :explanation (s/explain-str ::bc/transaction tx)})
      (let [blockchain' (swap! blockchain-state
                               (fn [state] (second (bc/new-transaction tx state))))
            idx (:index (bc/last-block blockchain'))]
        (json-response {:index (inc idx)})))))

(defn post-mine
  "POST /mine -> run proof-of-work, forge a block (including a mining reward),
   and return the new block."
  [_request]
  (let [timestamp (str (Instant/now))
        forge (fn [state]
                (let [last-proof (:proof (bc/last-block state))
                      proof (bc/proof-of-work last-proof)
                      reward (bc/transaction "0" "node" 1)
                      state+reward (update state :pendingTransactions conj reward)
                      [_block state'] (bc/new-block timestamp proof state+reward)]
                  state'))
        state' (swap! blockchain-state forge)]
    (json-response (bc/last-block state'))))

(def routes
  (route/expand-routes
   #{["/chain"        :get  get-chain          :route-name :get-chain]
     ["/transactions" :post [(body-params/body-params) post-transaction]
      :route-name :post-transaction]
     ["/mine"         :post post-mine          :route-name :post-mine]}))

(def service-map
  {::http/routes routes
   ::http/type   :jetty
   ::http/host   "0.0.0.0"   ; bind to all interfaces so the port is reachable
                             ; from outside the container (not just loopback)
   ::http/port   4000
   ::http/join?  true})

(defn -main
  [& _args]
  (println "Starting clojure-blockchain on http://localhost:4000")
  (http/start (http/create-server service-map)))
