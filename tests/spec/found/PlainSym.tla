---- MODULE PlainSym ----
\* The same with SYMMETRY.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS N
VARIABLES x, y, n
Init == x = [i \in N |-> {}] /\ y = {} /\ n = 0
Next == /\ n < 5 /\ n' = n + 1
        /\ \E i \in N :
                       \/ x' = [x EXCEPT ![i] = 1..0] /\ y' = {i}
                       \/ x' = [x EXCEPT ![i] = {}] /\ y' = 2..1
                       \/ x' = [x EXCEPT ![i] = {n}] /\ y' = {}
                       \/ x' = [j \in N |-> IF j = i THEN 1..n ELSE x[j]] /\ y' = y
Sym == Permutations(N)
Odd == ~(n = 5 /\ \E i \in N : x[i] = {} /\ \E j \in N : x[j] = {1, 2, 3, 4})
====
