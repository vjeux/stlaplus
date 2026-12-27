---- MODULE PlainBoth ----
\* The same with a VIEW and SYMMETRY.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS N
VARIABLES x, y, n
Init == x = [i \in N |-> <<>>] /\ y = [i \in N |-> {}] /\ n = 0
Next == /\ n < 5 /\ n' = n + 1
        /\ \E i \in N :
                       \/ x' = [x EXCEPT ![i] = Append(@, 1..0)] /\ y' = [y EXCEPT ![i] = 1..0]
                       \/ x' = [x EXCEPT ![i] = Append(@, {})] /\ y' = [y EXCEPT ![i] = {i}]
                       \/ x' = [x EXCEPT ![i] = <<{n}>>] /\ y' = [y EXCEPT ![i] = {}]
Sym == Permutations(N)
View == <<x, n>>
Odd == ~(n = 5 /\ \E i \in N : Len(x[i]) = 3 /\ x[i][2] = {} /\ y[i] # {})
====
