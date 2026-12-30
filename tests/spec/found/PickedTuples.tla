---- MODULE PickedTuples ----
\* A filter with a tuple of names.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == {<<p, q>> \in (0..2) \X (1..2) : p + n = q}
U == UNION {{<<1, 2>>, <<3>>}, {<<2, 1>>}}
G(n) == {<<p, q>> \in {t \in U \cup {<<n, 0>>} : TRUE} : p > q}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<Cardinality(F(1)), F(x), {q[1] : q \in F(0)}, Cardinality({<<p, q>> \in (0..2) \X (0..2) : p < q /\ q # x})>>
====
