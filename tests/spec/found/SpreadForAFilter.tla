---- MODULE SpreadForAFilter ----
\* A filter over all records that there can be is a loop that puts one bit after the other into its result, also beyond the first 64 of them.
\* compiler: -Dstla.compile.spread=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, msgs, a
Init == n = 0 /\ msgs = {} /\ a = 0
Send == n < 5 /\ \E x \in 0..9, y \in 0..8 : (x * 9 + y) % 23 = 4 * n /\ n' = n + 1 /\ msgs' = msgs \cup {[from |-> x, to |-> y]} /\ a' = a
Take == n = 5 /\ n' = 6 /\ msgs' = {m \in msgs : m.from > m.to \/ (m.to + a) % 3 = 1} /\ a' = Cardinality(msgs')
Next == Send \/ Take
====
