(defproject clojure-blockchain "0.1.0-SNAPSHOT"
  :description "A minimal blockchain HTTP API in idiomatic Clojure, using Pedestal.
                A Clojure port of the sibling `haskell-blockchain` project."
  :url "https://github.com/digital-asset/clojure-blockchain"
  :license {:name "BSD-3-Clause"}
  :dependencies [[org.clojure/clojure "1.12.0"]
                 [io.pedestal/pedestal.service "0.7.2"]
                 [io.pedestal/pedestal.jetty "0.7.2"]
                 [cheshire "5.13.0"]
                 [org.slf4j/slf4j-simple "2.0.16"]]
  :main ^:skip-aot clojure-blockchain.core
  :target-path "target/%s"
  :profiles {:uberjar {:aot :all}})
