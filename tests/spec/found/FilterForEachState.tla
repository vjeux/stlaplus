---- MODULE FilterForEachState ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* A filter over a constant set that TLC keeps as it was written, for each state: it goes through all of the set for the fingerprint, and once more to count the members.
EXTENDS Integers, FiniteSets
VARIABLES i, j, b, c
Pairs == {<<x, y>> \in (0..30) \X (0..30) : x <= y}
Mul(k) == {<<u, v>> \in Pairs : u * v = k}
Init == i \in 0..60 /\ j = 0 /\ b = Mul(i) /\ c = Cardinality(Mul(i + 1))
Next == j < 2 /\ j' = j + 1 /\ i' = i + 1 /\ b' = {p \in b : p[1] + p[2] > i'} /\ c' = Cardinality({r \in [a : 0..9, d : 0..9] : r.a + r.d = c + j})
Inv == (\E p \in Mul(i) : p[1] = p[2]) => c < 40
====
