---- MODULE PickedOneByChance ----
\* The condition stores a number and draws one by chance, so each time too many or too few shows. The function is kept as it was written, and is worked out for each use.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
Fun == [i \in Int |-> RandomElement(0..9)]
S(n) == {f \in [0..1 -> 0..RandomElement(1..3)] : TLCSet(7, TLCGet(7) + 1) /\ \E i \in 0..1 : Fun[f[i]] >= n}
N == {m \in Nat : TLCSet(7, TLCGet(7) + 10) /\ \A k \in 0..1 : RandomElement(0..9) > 3 + k}
Init == x = 0 /\ out = 0 /\ TLCSet(7, 0)
Next == x < 3 /\ x' = x + 1 /\ out' = <<[i \in 0..1 |-> i] \in S(5), [i \in 0..1 |-> 2] \in S(3), {k \in 0..5 : k \in N}, <<1>> \in S(0), TLCGet(7), RandomElement(0..99)>>
====
