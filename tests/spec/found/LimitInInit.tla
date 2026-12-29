---- MODULE LimitInInit ----
\* The same for the initial states, which code makes without a list of the filter.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a \in {x \in 0..20000 : x % 7 # 9}
Next == FALSE /\ UNCHANGED <<n, a>>
====
