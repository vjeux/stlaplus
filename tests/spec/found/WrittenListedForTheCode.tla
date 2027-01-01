---- MODULE WrittenListedForTheCode ----
\* The parts of a record are sets that TLC keeps as they were written. Something lists one of them in the middle of the search, and then it is asked in another way.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
Q == [cc |-> 0, bb |-> SUBSET {1, 2, 3}, aa |-> SUBSET {4, 5}]
U == [bb |-> UNION {{1, 2}, 3..4}, aa |-> UNION {{7, 8}, 9..9}]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 12 /\ n' = n + 1
        /\ out' = <<{n} \in Q.aa, {n} \in Q.bb, n \in U.aa, n \in U.bb, IF n = 5 THEN Cardinality(Q.bb) ELSE 0, IF n = 7 THEN Q.aa = SUBSET {5, 4} ELSE FALSE, IF n = 8 THEN ToString(U.bb) ELSE "", IF n = 9 THEN U.bb = 1..4 ELSE FALSE, IF n > 9 THEN ToString(U) ELSE "">>
====
