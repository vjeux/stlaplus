---- MODULE PickedBeforeAConstant ----
\* The condition asks for a constant which gets its value while the constants are worked out: S is a union first, and has a list later.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
CONSTANT C
S == UNION {{3, 0}, 1..2}
Before == {i \in S : PrintT(<<1, i>>)} # {}
N(k) == Cardinality({f \in [0..1 -> 0..2] : S = {0, 1, 2, 3} /\ f[0] = k})
OpC == N(0)
Then == N(0)
After == {i \in S : PrintT(<<2, i>>)} # {}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<C, Before, N(0), Then, After, N(1)>>
====
