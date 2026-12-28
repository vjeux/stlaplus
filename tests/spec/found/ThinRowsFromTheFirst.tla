---- MODULE ThinRowsFromTheFirst ----
\* The rows of states that are done lose the words that are not compared, beginning with the first piece. The code has to look for them there from then on.
\* compiler: -Dstla.compile.piece=7 -Dstla.compile.thin=true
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
