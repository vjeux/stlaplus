# sTLA+ 1.22.0 and TLC on public specifications

1,336 models from 60 projects that companies and foundations have published on GitHub. TLC takes 5h 07m for all of them and sTLA+ 7m 36s, so sTLA+ is 40 times as fast. Exit codes and numbers of states are the same in all of them.

Both ran with one worker on the same machine, 8 models at a time with 4 GB each, once for each model. TLC ran with Java 21 and `-XX:+UseParallelGC`, the fastest of six settings. The [page of version 1.0.0](https://github.com/vjeux/stlaplus/releases/tag/v1.0.0) lists the models. This was measured with version 1.15.0; 1.22.0 takes as long, see its [page](https://github.com/vjeux/stlaplus/releases/tag/v1.22.0).

| Project | Models | TLC | sTLA+ | Times as fast |
|---|---:|---:|---:|---:|
| [seaweedfs/seaweedfs](https://github.com/seaweedfs/seaweedfs) | 429 | 29m 02s | 27s | 65× |
| [microsoft/duroxide-pg](https://github.com/microsoft/duroxide-pg) | 22 | 28m 45s | 6.7s | 259× |
| [hyperledger/iroha](https://github.com/hyperledger/iroha) | 13 | 27m 21s | 9.6s | 171× |
| [informalsystems/apalache-tests](https://github.com/informalsystems/apalache-tests) | 65 | 26m 07s | 31s | 50× |
| [vanlightly/vsr-tlaplus](https://github.com/vanlightly/vsr-tlaplus) | 6 | 21m 12s | 1m 15s | 17× |
| [antithesishq/hashicorp-raft-formalized](https://github.com/antithesishq/hashicorp-raft-formalized) | 18 | 20m 52s | 37s | 34× |
| [nvidia/stdexec](https://github.com/nvidia/stdexec) | 49 | 19m 52s | 14s | 83× |
| [pingcap/tla-plus](https://github.com/pingcap/tla-plus) | 46 | 15m 16s | 24s | 38× |
| [vanlightly/s3-wal-collection](https://github.com/vanlightly/s3-wal-collection) | 6 | 14m 15s | 12s | 68× |
| [antithesishq/etcd-raft-formalized](https://github.com/antithesishq/etcd-raft-formalized) | 12 | 12m 18s | 16s | 47× |
| [vanlightly/kafka-tlaplus](https://github.com/vanlightly/kafka-tlaplus) | 20 | 12m 13s | 13s | 58× |
| [supabase/realtime](https://github.com/supabase/realtime) | 16 | 9m 40s | 5.8s | 100× |
| [cockroachdb/cockroach](https://github.com/cockroachdb/cockroach) | 1 | 8m 35s | 13s | 39× |
| [neondatabase/neon](https://github.com/neondatabase/neon) | 2 | 7m 32s | 9.6s | 47× |
| [informalsystems/hermes](https://github.com/informalsystems/hermes) | 2 | 6m 35s | 2.9s | 137× |
| [vanlightly/log-drive-specs](https://github.com/vanlightly/log-drive-specs) | 4 | 6m 15s | 1.0s | 371× |
| [microsoft/ccf](https://github.com/microsoft/ccf) | 10 | 5m 26s | 33s | 9.9× |
| [github/gh-aw](https://github.com/github/gh-aw) | 175 | 5m 10s | 12s | 26× |
| [vanlightly/formal-methods-playground](https://github.com/vanlightly/formal-methods-playground) | 4 | 5m 08s | 2.4s | 127× |
| [mongodb/mongo](https://github.com/mongodb/mongo) | 5 | 3m 49s | 2.6s | 86× |
| [dfinity/formal-models](https://github.com/dfinity/formal-models) | 2 | 3m 03s | 1.1s | 159× |
| [microsoft/duroxide](https://github.com/microsoft/duroxide) | 115 | 2m 35s | 20s | 7.9× |
| [microsoft/pilotswarm](https://github.com/microsoft/pilotswarm) | 25 | 2m 35s | 1.5s | 101× |
| [nvidia/hyperflare-inference](https://github.com/nvidia/hyperflare-inference) | 19 | 2m 06s | 3.4s | 37× |
| [tikv/tlaplus-specs](https://github.com/tikv/tlaplus-specs) | 1 | 1m 34s | 1.4s | 68× |
| [mongodb-labs/conflict-free-si-specs](https://github.com/mongodb-labs/conflict-free-si-specs) | 1 | 1m 30s | 51s | 1.7× |
| [intel/dokimi](https://github.com/intel/dokimi) | 24 | 1m 17s | 1.1s | 72× |
| [vanlightly/raft-tlaplus](https://github.com/vanlightly/raft-tlaplus) | 6 | 1m 07s | 14s | 4.7× |
| [apalache-mc/apalache](https://github.com/apalache-mc/apalache) | 97 | 49s | 1.6s | 30× |
| [golang/proposal](https://github.com/golang/proposal) | 1 | 36s | 0.12s | 299× |
| [google/bgpr](https://github.com/google/bgpr) | 2 | 35s | 0.29s | 122× |
| [informalsystems/apalache-bench](https://github.com/informalsystems/apalache-bench) | 7 | 35s | 0.30s | 117× |
| [tursodatabase/turso](https://github.com/tursodatabase/turso) | 1 | 25s | 0.24s | 106× |
| [microsoft/tlalink](https://github.com/microsoft/tlalink) | 34 | 25s | 0.56s | 44× |
| [oxidecomputer/quartz](https://github.com/oxidecomputer/quartz) | 4 | 18s | 0.28s | 64× |
| [moby/swarmkit](https://github.com/moby/swarmkit) | 2 | 16s | 1.2s | 14× |
| [linkedin/venice](https://github.com/linkedin/venice) | 2 | 15s | 1.9s | 8.0× |
| [mongodb-labs/vldb25-dist-txns](https://github.com/mongodb-labs/vldb25-dist-txns) | 8 | 13s | 2.9s | 4.6× |
| [vanlightly/bookkeeper-tlaplus](https://github.com/vanlightly/bookkeeper-tlaplus) | 3 | 12s | 0.46s | 27× |
| [cloudflare/agents](https://github.com/cloudflare/agents) | 8 | 9.2s | 0.26s | 35× |
| [milvus-io/milvus](https://github.com/milvus-io/milvus) | 4 | 7.0s | 0.31s | 23× |
| [google/cybernetic-agent-governance-engine](https://github.com/google/cybernetic-agent-governance-engine) | 8 | 6.9s | 0.17s | 41× |
| [microsoft/webui](https://github.com/microsoft/webui) | 10 | 5.7s | 0.27s | 21× |
| [dfinity/ic](https://github.com/dfinity/ic) | 6 | 5.4s | 0.22s | 25× |
| [vanlightly/table-formats-tlaplus](https://github.com/vanlightly/table-formats-tlaplus) | 2 | 4.4s | 0.64s | 6.8× |
| [microsoft/tlaplus-workshops](https://github.com/microsoft/tlaplus-workshops) | 4 | 3.7s | 0.31s | 12× |
| [tarantool/tarantool](https://github.com/tarantool/tarantool) | 4 | 3.6s | 1.1s | 3.3× |
| [block/buzz](https://github.com/block/buzz) | 5 | 3.5s | 0.09s | 39× |
| [cloudflare/mcp](https://github.com/cloudflare/mcp) | 5 | 2.6s | 0.05s | 52× |
| [informalsystems/modelator](https://github.com/informalsystems/modelator) | 5 | 2.4s | 0.05s | 48× |
| [informalsystems/modelator-py](https://github.com/informalsystems/modelator-py) | 5 | 2.3s | 0.05s | 46× |
| [oceanbase/formal-verification](https://github.com/oceanbase/formal-verification) | 2 | 2.2s | 0.48s | 4.6× |
| [apache/cassandra](https://github.com/apache/cassandra) | 2 | 2.0s | 0.14s | 15× |
| [surrealdb/surrealdb](https://github.com/surrealdb/surrealdb) | 1 | 1.4s | 0.02s | 68× |
| [oxia-db/oxia](https://github.com/oxia-db/oxia) | 1 | 1.0s | 0.17s | 5.9× |
| [oxidecomputer/omicron](https://github.com/oxidecomputer/omicron) | 1 | 0.73s | 0.03s | 24× |
| [tezedge/tezedge-specification](https://github.com/tezedge/tezedge-specification) | 1 | 0.64s | 0.02s | 32× |
| [elastic/elasticsearch-formal-models](https://github.com/elastic/elasticsearch-formal-models) | 1 | 0.60s | 0.02s | 30× |
| [informalsystems/agoric-kernel-models](https://github.com/informalsystems/agoric-kernel-models) | 1 | 0.60s | 0.03s | 20× |
| [clickhouse/loom](https://github.com/clickhouse/loom) | 1 | 0.54s | 0.01s | 54× |

## With eight workers

187 of these models are long: with one worker, TLC needs more than 5 seconds for each of them. With eight, it takes 59m 36s for them and sTLA+ 5m 02s, so sTLA+ is 12 times as fast. They ran one at a time. Exit codes are the same in all but one: that model has two errors, and with several workers TLC does not always report the same one.

With `SYMMETRY` and with temporal properties only one worker of sTLA+ searches, so more workers do not help there yet. 3 models are slower than with TLC:

| Model | Project | TLC | sTLA+ |
|---|---|---:|---:|
| SnapshotIsolation | mongodb-labs/conflict-free-si-specs | 15s | 51s |
| MCabs | microsoft/ccf | 3.6s | 11s |
| CheckpointReservation | nvidia/hyperflare-inference | 2.5s | 2.9s |
