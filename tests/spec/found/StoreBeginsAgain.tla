---- MODULE StoreBeginsAgain ----
\* When there is no more room for the states, there is another store that only knows the fingerprints of those that are done. States that are the same up to symmetry, or in the view, have to stay the same for it.
\* compiler: -Dstla.compile.piece=7 -Dstla.compile.rows=200 -Dstla.compile.after=5
EXTENDS Naturals, FiniteSets, TLC
CONSTANTS Node, none
VARIABLES to, sees, n
Init == to = [x \in Node |-> none] /\ sees = [x \in Node |-> {}] /\ n = 0
See(i, j) == sees' = [sees EXCEPT ![i] = @ \cup {j}] /\ n' = n + 1 /\ UNCHANGED to
Go(i, j) == to' = [to EXCEPT ![i] = j] /\ n' = n + 1 /\ UNCHANGED sees
Stop(i) == to[i] # none /\ to' = [to EXCEPT ![i] = none] /\ n' = n + 1 /\ UNCHANGED sees
Next == n < 6 /\ \E i, j \in Node : See(i, j) \/ Go(i, j) \/ Stop(i)
Sym == Permutations(Node)
View == <<to, sees>>
Inv == n <= 6
====
