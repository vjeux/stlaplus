---- MODULE PickedWithNames ----
\* Names around the filter: arguments that print, one that nobody asks for, a LET, and those of two sets.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n, m) == {f \in [0..1 -> 0..2] : f[0] = n /\ (f[1] = 0 \/ f[1] = m)}
G(n, m) == LET s == F(n, m) IN <<Cardinality(s), \E f \in s : f[1] > 0, s = s>>
H(n) == LET z == Print(<<"z", n>>, n + 1) IN Cardinality({f \in [0..1 -> 0..2] : f[0] = z})
Q(S) == {Cardinality({f \in [0..1 -> 0..2] : f[0] = i /\ f[1] < j}) : i \in S, j \in 0..2}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<G(1, 2), G(7, Print("never", 1)), G(1, Print("m", 1)), H(1), H(x), Q({0, 1}), Q({x})>>
====
