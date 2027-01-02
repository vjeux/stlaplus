---- MODULE LeadsToAfterTheConstantWasListed ----
\* No view: D is a constant that TLC keeps as it was written, with one member twice, until D = D lists it in the state n = 3. When the state n = 2 gets the second node of the tableau, TLC asks for its next states and about these once more: then the fold over D says 3 for n = 1, and not 4 as the first time. Here the first answer was kept, and the violated property was missed.
EXTENDS Integers, FiniteSetsExt
D == [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}]
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 4 /\ (n = 3 => D = D)
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Prop == (n = 2) ~> (n = 1 /\ FoldSet(LAMBDA x, k : k + 1, 0, D) = 4)
====
