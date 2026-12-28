---- MODULE LateFormThinRows ----
\* After the rows of the states that are done have lost what is not compared, a value comes that needs another layout: these rows can't be written again.
\* many states
\* compiler: -Dstla.compile.piece=7 -Dstla.compile.thin=true -Dstla.compile.after=5 -Dstla.compile.infer=false
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS Node, none
VARIABLES to, sees, big, last, n
Init == to = [x \in Node |-> none] /\ sees = [x \in Node |-> {}] /\ big = 0 /\ last = none /\ n = 0
See(i, j) == sees' = [sees EXCEPT ![i] = @ \cup {j}] /\ n' = n + 1 /\ UNCHANGED <<to, big, last>>
Go(i, j) == to' = [to EXCEPT ![i] = j] /\ n' = n + 1 /\ UNCHANGED <<sees, big, last>>
Late(i) == n > 4 /\ n' = n + 1 /\ big' = big + 100000 /\ last' = (IF n = 6 THEN <<to[i], "far">> ELSE i) /\ UNCHANGED <<to, sees>>
Next == n < 8 /\ \E i, j \in Node : See(i, j) \/ Go(i, j) \/ Late(i)
Sym == Permutations(Node)
View == <<to, sees, big, last>>
Inv == big <= 400000
====
