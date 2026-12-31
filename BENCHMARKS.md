# sTLA+ 1.39.0 and TLC on public specifications

1,336 models from 60 projects that companies and foundations have published on GitHub. TLC takes 5h 04m for all of them and sTLA+ 6m 08s, so sTLA+ is 50 times as fast. Exit codes and numbers of states are the same in all of them.

Both ran with one worker on the same machine, 8 models at a time with 4 GB each, once for each model. TLC ran with Java 21 and `-XX:+UseParallelGC`, the fastest of six settings. The [page of version 1.0.0](https://github.com/vjeux/stlaplus/releases/tag/v1.0.0) lists the models. This was measured with version 1.34.0; 1.39.0 takes about as long, see its [page](https://github.com/vjeux/stlaplus/releases/tag/v1.39.0).

| Project | Models | TLC | sTLA+ | Times as fast |
|---|---:|---:|---:|---:|
| [microsoft/duroxide-pg](https://github.com/microsoft/duroxide-pg) | 22 | 28m 35s | 6.4s | 268× |
| [seaweedfs/seaweedfs](https://github.com/seaweedfs/seaweedfs) | 429 | 28m 34s | 26s | 65× |
| [hyperledger/iroha](https://github.com/hyperledger/iroha) | 13 | 27m 12s | 9.4s | 173× |
| [informalsystems/apalache-tests](https://github.com/informalsystems/apalache-tests) | 65 | 25m 52s | 31s | 50× |
| [vanlightly/vsr-tlaplus](https://github.com/vanlightly/vsr-tlaplus) | 6 | 20m 52s | 49s | 26× |
| [antithesishq/hashicorp-raft-formalized](https://github.com/antithesishq/hashicorp-raft-formalized) | 18 | 20m 49s | 35s | 35× |
| [nvidia/stdexec](https://github.com/nvidia/stdexec) | 49 | 19m 48s | 15s | 81× |
| [pingcap/tla-plus](https://github.com/pingcap/tla-plus) | 46 | 15m 07s | 23s | 40× |
| [vanlightly/s3-wal-collection](https://github.com/vanlightly/s3-wal-collection) | 6 | 14m 12s | 13s | 67× |
| [antithesishq/etcd-raft-formalized](https://github.com/antithesishq/etcd-raft-formalized) | 12 | 12m 14s | 15s | 49× |
| [vanlightly/kafka-tlaplus](https://github.com/vanlightly/kafka-tlaplus) | 20 | 12m 03s | 12s | 61× |
| [supabase/realtime](https://github.com/supabase/realtime) | 16 | 9m 32s | 5.8s | 100× |
| [cockroachdb/cockroach](https://github.com/cockroachdb/cockroach) | 1 | 8m 33s | 12s | 42× |
| [neondatabase/neon](https://github.com/neondatabase/neon) | 2 | 7m 38s | 9.6s | 48× |
| [informalsystems/hermes](https://github.com/informalsystems/hermes) | 2 | 6m 37s | 2.4s | 169× |
| [vanlightly/log-drive-specs](https://github.com/vanlightly/log-drive-specs) | 4 | 6m 16s | 1.1s | 345× |
| [microsoft/ccf](https://github.com/microsoft/ccf) | 10 | 5m 18s | 26s | 12× |
| [vanlightly/formal-methods-playground](https://github.com/vanlightly/formal-methods-playground) | 4 | 5m 08s | 2.0s | 153× |
| [github/gh-aw](https://github.com/github/gh-aw) | 175 | 4m 54s | 12s | 25× |
| [mongodb/mongo](https://github.com/mongodb/mongo) | 5 | 4m 07s | 2.7s | 92× |
| [dfinity/formal-models](https://github.com/dfinity/formal-models) | 2 | 3m 10s | 1.2s | 162× |
| [microsoft/pilotswarm](https://github.com/microsoft/pilotswarm) | 25 | 2m 32s | 1.4s | 106× |
| [microsoft/duroxide](https://github.com/microsoft/duroxide) | 115 | 2m 25s | 19s | 7.6× |
| [nvidia/hyperflare-inference](https://github.com/nvidia/hyperflare-inference) | 19 | 2m 02s | 2.9s | 42× |
| [tikv/tlaplus-specs](https://github.com/tikv/tlaplus-specs) | 1 | 1m 31s | 1.4s | 67× |
| [mongodb-labs/conflict-free-si-specs](https://github.com/mongodb-labs/conflict-free-si-specs) | 1 | 1m 26s | 14s | 6.2× |
| [intel/dokimi](https://github.com/intel/dokimi) | 24 | 1m 15s | 1.0s | 72× |
| [vanlightly/raft-tlaplus](https://github.com/vanlightly/raft-tlaplus) | 6 | 1m 06s | 5.5s | 12× |
| [apalache-mc/apalache](https://github.com/apalache-mc/apalache) | 97 | 43s | 1.7s | 26× |
| [google/bgpr](https://github.com/google/bgpr) | 2 | 35s | 0.29s | 121× |
| [informalsystems/apalache-bench](https://github.com/informalsystems/apalache-bench) | 7 | 34s | 0.31s | 110× |
| [golang/proposal](https://github.com/golang/proposal) | 1 | 32s | 0.12s | 268× |
| [tursodatabase/turso](https://github.com/tursodatabase/turso) | 1 | 25s | 0.31s | 81× |
| [microsoft/tlalink](https://github.com/microsoft/tlalink) | 34 | 22s | 0.57s | 38× |
| [oxidecomputer/quartz](https://github.com/oxidecomputer/quartz) | 4 | 18s | 0.30s | 59× |
| [moby/swarmkit](https://github.com/moby/swarmkit) | 2 | 16s | 0.78s | 21× |
| [linkedin/venice](https://github.com/linkedin/venice) | 2 | 15s | 2.0s | 7.5× |
| [vanlightly/bookkeeper-tlaplus](https://github.com/vanlightly/bookkeeper-tlaplus) | 3 | 13s | 0.30s | 43× |
| [mongodb-labs/vldb25-dist-txns](https://github.com/mongodb-labs/vldb25-dist-txns) | 8 | 13s | 2.7s | 4.7× |
| [cloudflare/agents](https://github.com/cloudflare/agents) | 8 | 8.6s | 0.26s | 33× |
| [google/cybernetic-agent-governance-engine](https://github.com/google/cybernetic-agent-governance-engine) | 8 | 6.3s | 0.16s | 39× |
| [milvus-io/milvus](https://github.com/milvus-io/milvus) | 4 | 6.0s | 0.32s | 19× |
| [microsoft/webui](https://github.com/microsoft/webui) | 10 | 4.9s | 0.26s | 19× |
| [dfinity/ic](https://github.com/dfinity/ic) | 6 | 4.9s | 0.20s | 24× |
| [vanlightly/table-formats-tlaplus](https://github.com/vanlightly/table-formats-tlaplus) | 2 | 4.2s | 0.53s | 8.0× |
| [tarantool/tarantool](https://github.com/tarantool/tarantool) | 4 | 3.3s | 1.1s | 3.2× |
| [microsoft/tlaplus-workshops](https://github.com/microsoft/tlaplus-workshops) | 4 | 3.2s | 0.32s | 10× |
| [block/buzz](https://github.com/block/buzz) | 5 | 3.2s | 0.10s | 32× |
| [cloudflare/mcp](https://github.com/cloudflare/mcp) | 5 | 2.2s | 0.05s | 44× |
| [informalsystems/modelator](https://github.com/informalsystems/modelator) | 5 | 2.1s | 0.05s | 42× |
| [informalsystems/modelator-py](https://github.com/informalsystems/modelator-py) | 5 | 2.1s | 0.05s | 42× |
| [oceanbase/formal-verification](https://github.com/oceanbase/formal-verification) | 2 | 2.0s | 0.49s | 4.1× |
| [apache/cassandra](https://github.com/apache/cassandra) | 2 | 1.8s | 0.15s | 12× |
| [surrealdb/surrealdb](https://github.com/surrealdb/surrealdb) | 1 | 1.3s | 0.02s | 63× |
| [oxia-db/oxia](https://github.com/oxia-db/oxia) | 1 | 1.0s | 0.12s | 8.6× |
| [oxidecomputer/omicron](https://github.com/oxidecomputer/omicron) | 1 | 0.69s | 0.03s | 23× |
| [elastic/elasticsearch-formal-models](https://github.com/elastic/elasticsearch-formal-models) | 1 | 0.61s | 0.02s | 31× |
| [tezedge/tezedge-specification](https://github.com/tezedge/tezedge-specification) | 1 | 0.58s | 0.02s | 29× |
| [informalsystems/agoric-kernel-models](https://github.com/informalsystems/agoric-kernel-models) | 1 | 0.52s | 0.03s | 17× |
| [clickhouse/loom](https://github.com/clickhouse/loom) | 1 | 0.44s | 0.01s | 44× |

## With eight workers

187 of these models are long: with one worker, TLC needs more than 5 seconds for each of them. With eight, it takes 58m 14s for them and sTLA+ 1m 52s, so sTLA+ is 31 times as fast. They ran one at a time. Exit codes are the same in all but one: that model has two errors, and with several workers TLC does not always report the same one.

With temporal properties only one worker of sTLA+ 1.34.0 searches; since version 1.36.0 several do. None of these models is slower than with TLC.
