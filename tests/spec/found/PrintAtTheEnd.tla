---- MODULE PrintAtTheEnd ----
\* The next-state action fails in a state for which a predicate prints. TLC puts this state into its graph, too.
EXTENDS Integers, TLC
VARIABLES n
Init == n = 0
Up == n < 5 /\ PrintT(<<"up", n>>) /\ n' = n + 1 /\ (n = 3 => <<1, 2>>[n] = 1)
Turn == n' = n
Next == Turn \/ Up
Spec == Init /\ [][Next]_n /\ WF_n(Up)
Again == <>(n = 5 /\ PrintT(<<"end", n>>))
====
