---- MODULE AnswersThatListAConstant ----
\* Definitions that list or sort a constant that TLC keeps as it was written. Who comes first does it; whoever gets the kept answer mustn't leave it out if nobody has done it since.
EXTENDS Integers, Sequences, TLC, FiniteSets
CONSTANT K
VARIABLES n, out
A == {3, 1, 2}
B == {<<2, 1>>, <<1, 2>>}
P == SUBSET {1, 2}
S2 == {i \in 1..5 : i > 2}
G == [i \in {2, 1} |-> [z |-> i, b |-> 0]]
UsesA(z) == IF z > 1 /\ A = {1, 2, 3} THEN z ELSE z + 7
UsesB(z) == IF z > 1 /\ <<1, 2>> \in B THEN z ELSE z + 7
UsesP(z) == IF z > 1 /\ {1} \in P /\ Cardinality(P) = 4 THEN z ELSE z + 7
UsesS(z) == IF z > 1 /\ S2 = {3, 4, 5} THEN z ELSE z + 7
UsesG(z) == IF z > 1 /\ G = [i \in {1, 2} |-> [b |-> 0, z |-> i]] THEN z ELSE z + 7
UsesK(z) == IF z > 1 /\ K = {1, 2, 3} THEN z ELSE z + 7
All == <<ToString(A), ToString(B), ToString(P), ToString(S2), ToString(G), ToString(K)>>
Init == n = 0 /\ out = <<>>
Next == /\ n < 14 /\ n' = n + 1
        /\ out' = <<All, UsesA(n % 4), UsesA(n % 4), ToString(A), UsesB(n % 4), UsesB(n % 4), UsesP(n % 3), UsesP(n % 3), UsesS(n % 4), UsesS(n % 4), UsesG(n % 4), UsesG(n % 4), UsesK(n % 4), UsesK(n % 4), All>>
====
