---- MODULE KeptWithNamesOfALet ----
\* TLC keeps f as it was written, with the z of the LET. In ENABLED it works z out once more, and prints once more, and again when somebody asks outside of it.
EXTENDS Integers, FiniteSets, TLC
VARIABLES x, y
Mk(a) == LET z == Print(<<"z", a>>, a + 1) IN [i \in SUBSET {1, 2} |-> z + Cardinality(i)]
Init == x = 1 /\ y = 0
Next == x < 5 /\ x' = x + 1 /\ y' = 0
Inv == \A f \in {Mk(x)} : f[{}] > 0 /\ ENABLED (x' = f[{1}] /\ y' = 0) /\ f[{2}] = x + 2
====
