---- MODULE KeptUpToSymmetry ----
\* A permutation makes a list of a set that TLC keeps as it was written. States are the same up to symmetry whatever way their sets were written.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS p1, p2, p3
P == {p1, p2, p3}
VARIABLES n, f, x
Init == n = 0 /\ f \in {{p1} \X P, P \X {p2}, {<<p3, p1>>, <<p3, p2>>, <<p3, p3>>}} /\ x = p1
Next == n < 5 /\ n' = n + 1 /\ x' \in P /\ (f' = f \/ f' = {x} \X P \/ f' = f \cup {<<x, x>>})
Say == n # 3 \/ PrintT(<<Cardinality(f), <<x, x>> \in f>>)
Same == Permutations(P)
====
