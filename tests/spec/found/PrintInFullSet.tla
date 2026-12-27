---- MODULE PrintInFullSet ----
\* TLC's set of next states gets larger as soon as it has 8 of them and the state itself comes once more. That changes the order in which the fairness is evaluated.
EXTENDS Integers, TLC
VARIABLES n
Init == n = 0
Next == n' \in 0..7
Spec == Init /\ [][Next]_n /\ WF_n(n' \in 0..7 /\ PrintT(<<n, n'>>))
Again == []<>(n >= 0)
====
