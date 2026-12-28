---- MODULE DumpedWithAView ----
\* With a VIEW TLC takes the fingerprint of something else, and nobody sorts the argument of f, because it is the only one. So -dump writes the fields of the record in the order in which they stand here.
EXTENDS Integers, TLC
VARIABLES n, a, f
Init == n = 0 /\ a = 1 /\ f = (1 :> 1)
Next == n < 6 /\ n' = n + 1 /\ a' = a /\ f' = ([b |-> 1, a |-> 1] :> 1)
Vw == <<n, a>>
====
