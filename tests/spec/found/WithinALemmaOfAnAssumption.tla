---- MODULE WithinALemmaOfAnAssumption ----
\* Only an assumption asks, and it is worked out before the search begins: as in MCReachabilityTestAllGraphs of the TLA+ examples.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I(x) == INSTANCE WithinLemmas WITH K <- x
Test == <<\A x \in 1..5 : I(x)!Same, \A x \in 1..5 : I(x)!Text>>
ASSUME \A i \in DOMAIN Test : Test[i]
More == {[a |-> I(x)!Same, b |-> x] : x \in 1..40}
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<Test, More>>
====
