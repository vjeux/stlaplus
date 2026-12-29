# sTLA+ 1.13.0 and TLC on public specifications

1,336 models from 60 projects that companies and foundations have published on GitHub. TLC takes 5h 07m for all of them and sTLA+ 8m 35s, so sTLA+ is 36 times as fast. Exit codes and numbers of states are the same in all of them.

Both ran with one worker on the same machine, 8 models at a time with 4 GB each, once for each model. TLC ran with Java 21 and `-XX:+UseParallelGC`, the fastest of six settings. The [page of version 1.0.0](https://github.com/vjeux/stlaplus/releases/tag/v1.0.0) lists the models.

| Project | Models | TLC | sTLA+ | Times as fast |
|---|---:|---:|---:|---:|
| [seaweedfs/seaweedfs](https://github.com/seaweedfs/seaweedfs) | 429 | 29m 02s | 29s | 59× |
| [microsoft/duroxide-pg](https://github.com/microsoft/duroxide-pg) | 22 | 28m 45s | 7.3s | 236× |
| [hyperledger/iroha](https://github.com/hyperledger/iroha) | 13 | 27m 21s | 12s | 134× |
| [informalsystems/apalache-tests](https://github.com/informalsystems/apalache-tests) | 65 | 26m 07s | 34s | 46× |
| [vanlightly/vsr-tlaplus](https://github.com/vanlightly/vsr-tlaplus) | 6 | 21m 12s | 1m 23s | 15× |
| [antithesishq/hashicorp-raft-formalized](https://github.com/antithesishq/hashicorp-raft-formalized) | 18 | 20m 52s | 41s | 30× |
| [nvidia/stdexec](https://github.com/nvidia/stdexec) | 49 | 19m 52s | 16s | 75× |
| [pingcap/tla-plus](https://github.com/pingcap/tla-plus) | 46 | 15m 16s | 27s | 34× |
| [vanlightly/s3-wal-collection](https://github.com/vanlightly/s3-wal-collection) | 6 | 14m 15s | 15s | 59× |
| [antithesishq/etcd-raft-formalized](https://github.com/antithesishq/etcd-raft-formalized) | 12 | 12m 18s | 16s | 46× |
| [vanlightly/kafka-tlaplus](https://github.com/vanlightly/kafka-tlaplus) | 20 | 12m 13s | 14s | 52× |
| [supabase/realtime](https://github.com/supabase/realtime) | 16 | 9m 40s | 6.3s | 92× |
| [cockroachdb/cockroach](https://github.com/cockroachdb/cockroach) | 1 | 8m 35s | 14s | 38× |
| [neondatabase/neon](https://github.com/neondatabase/neon) | 2 | 7m 32s | 10s | 45× |
| [informalsystems/hermes](https://github.com/informalsystems/hermes) | 2 | 6m 35s | 3.1s | 128× |
| [vanlightly/log-drive-specs](https://github.com/vanlightly/log-drive-specs) | 4 | 6m 15s | 1.3s | 300× |
| [microsoft/ccf](https://github.com/microsoft/ccf) | 10 | 5m 26s | 37s | 8.8× |
| [github/gh-aw](https://github.com/github/gh-aw) | 175 | 5m 10s | 13s | 23× |
| [vanlightly/formal-methods-playground](https://github.com/vanlightly/formal-methods-playground) | 4 | 5m 08s | 2.9s | 107× |
| [mongodb/mongo](https://github.com/mongodb/mongo) | 5 | 3m 49s | 2.9s | 80× |
| [dfinity/formal-models](https://github.com/dfinity/formal-models) | 2 | 3m 03s | 1.5s | 121× |
| [microsoft/duroxide](https://github.com/microsoft/duroxide) | 115 | 2m 35s | 23s | 6.8× |
| [microsoft/pilotswarm](https://github.com/microsoft/pilotswarm) | 25 | 2m 35s | 1.7s | 89× |
| [nvidia/hyperflare-inference](https://github.com/nvidia/hyperflare-inference) | 19 | 2m 06s | 3.7s | 34× |
| [tikv/tlaplus-specs](https://github.com/tikv/tlaplus-specs) | 1 | 1m 34s | 1.5s | 62× |
| [mongodb-labs/conflict-free-si-specs](https://github.com/mongodb-labs/conflict-free-si-specs) | 1 | 1m 30s | 53s | 1.7× |
| [intel/dokimi](https://github.com/intel/dokimi) | 24 | 1m 17s | 1.2s | 62× |
| [vanlightly/raft-tlaplus](https://github.com/vanlightly/raft-tlaplus) | 6 | 1m 07s | 16s | 4.2× |
| [apalache-mc/apalache](https://github.com/apalache-mc/apalache) | 97 | 49s | 1.8s | 28× |
| [golang/proposal](https://github.com/golang/proposal) | 1 | 36s | 0.12s | 299× |
| [google/bgpr](https://github.com/google/bgpr) | 2 | 35s | 0.33s | 107× |
| [informalsystems/apalache-bench](https://github.com/informalsystems/apalache-bench) | 7 | 35s | 0.34s | 103× |
| [tursodatabase/turso](https://github.com/tursodatabase/turso) | 1 | 25s | 0.33s | 77× |
| [microsoft/tlalink](https://github.com/microsoft/tlalink) | 34 | 25s | 0.62s | 40× |
| [oxidecomputer/quartz](https://github.com/oxidecomputer/quartz) | 4 | 18s | 0.29s | 62× |
| [moby/swarmkit](https://github.com/moby/swarmkit) | 2 | 16s | 3.7s | 4.4× |
| [linkedin/venice](https://github.com/linkedin/venice) | 2 | 15s | 12s | 1.3× |
| [mongodb-labs/vldb25-dist-txns](https://github.com/mongodb-labs/vldb25-dist-txns) | 8 | 13s | 4.0s | 3.4× |
| [vanlightly/bookkeeper-tlaplus](https://github.com/vanlightly/bookkeeper-tlaplus) | 3 | 12s | 0.41s | 30× |
| [cloudflare/agents](https://github.com/cloudflare/agents) | 8 | 9.2s | 0.27s | 34× |
| [milvus-io/milvus](https://github.com/milvus-io/milvus) | 4 | 7.0s | 0.35s | 20× |
| [google/cybernetic-agent-governance-engine](https://github.com/google/cybernetic-agent-governance-engine) | 8 | 6.9s | 0.19s | 36× |
| [microsoft/webui](https://github.com/microsoft/webui) | 10 | 5.7s | 0.28s | 20× |
| [dfinity/ic](https://github.com/dfinity/ic) | 6 | 5.4s | 0.24s | 22× |
| [vanlightly/table-formats-tlaplus](https://github.com/vanlightly/table-formats-tlaplus) | 2 | 4.4s | 0.68s | 6.4× |
| [microsoft/tlaplus-workshops](https://github.com/microsoft/tlaplus-workshops) | 4 | 3.7s | 0.31s | 12× |
| [tarantool/tarantool](https://github.com/tarantool/tarantool) | 4 | 3.6s | 1.1s | 3.2× |
| [block/buzz](https://github.com/block/buzz) | 5 | 3.5s | 0.10s | 35× |
| [cloudflare/mcp](https://github.com/cloudflare/mcp) | 5 | 2.6s | 0.06s | 43× |
| [informalsystems/modelator](https://github.com/informalsystems/modelator) | 5 | 2.4s | 0.06s | 40× |
| [informalsystems/modelator-py](https://github.com/informalsystems/modelator-py) | 5 | 2.3s | 0.05s | 46× |
| [oceanbase/formal-verification](https://github.com/oceanbase/formal-verification) | 2 | 2.2s | 0.55s | 4.0× |
| [apache/cassandra](https://github.com/apache/cassandra) | 2 | 2.0s | 0.17s | 12× |
| [surrealdb/surrealdb](https://github.com/surrealdb/surrealdb) | 1 | 1.4s | 0.02s | 68× |
| [oxia-db/oxia](https://github.com/oxia-db/oxia) | 1 | 1.0s | 0.18s | 5.6× |
| [oxidecomputer/omicron](https://github.com/oxidecomputer/omicron) | 1 | 0.73s | 0.03s | 24× |
| [tezedge/tezedge-specification](https://github.com/tezedge/tezedge-specification) | 1 | 0.64s | 0.02s | 32× |
| [elastic/elasticsearch-formal-models](https://github.com/elastic/elasticsearch-formal-models) | 1 | 0.60s | 0.02s | 30× |
| [informalsystems/agoric-kernel-models](https://github.com/informalsystems/agoric-kernel-models) | 1 | 0.60s | 0.04s | 15× |
| [clickhouse/loom](https://github.com/clickhouse/loom) | 1 | 0.54s | 0.01s | 54× |

## With eight workers

187 of these models are long: with one worker, TLC needs more than 5 seconds for each of them. With eight, it takes 59m 36s for them and sTLA+ 5m 19s, so sTLA+ is 11 times as fast. They ran one at a time. Exit codes are the same in all but one: that model has two errors, and with several workers TLC does not always report the same one.

With `SYMMETRY` and with temporal properties only one worker of sTLA+ searches, so more workers do not help there yet. 4 models are slower than with TLC:

| Model | Project | TLC | sTLA+ |
|---|---|---:|---:|
| SnapshotIsolation | mongodb-labs/conflict-free-si-specs | 15s | 52s |
| MCabs | microsoft/ccf | 3.6s | 11s |
| MCleapfrog | linkedin/venice | 5.3s | 11s |
| KRaft | vanlightly/raft-tlaplus | 3.3s | 3.4s |
