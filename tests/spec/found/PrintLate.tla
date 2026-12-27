---- MODULE PrintLate ----
\* The state with n = 1 gets another node of the tableau when it is done already: a behavior comes back to it after n = 2. TLC makes its next states once more then, and prints again.
EXTENDS Integers, TLC
VARIABLES n
Init == n = 0
Up == n < 3 /\ n' = n + 1 /\ PrintT(<<"up", n>>)
Back == n > 1 /\ n' = 1
Next == Up \/ Back
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Again == (n = 2) ~> (n = 3 /\ PrintT(<<"there", n>>))
====
