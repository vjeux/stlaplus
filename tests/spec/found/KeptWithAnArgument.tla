---- MODULE KeptWithAnArgument ----
\* The same with an argument that prints: TLC works it out for the call, in ENABLED, and once more outside.
EXTENDS Integers, FiniteSets, TLC
VARIABLES x, y
Mk(a) == [i \in SUBSET {1, 2} |-> a + Cardinality(i)]
Init == x = 1 /\ y = 0
Next == x < 5 /\ x' = x + 1 /\ y' = 0
Inv == \A f \in {Mk(Print("a", x + 1))} : f[{}] > 0 /\ ENABLED (x' = f[{1}] /\ y' = 0) /\ f[{2}] = x + 2
====
