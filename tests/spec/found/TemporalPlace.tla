---- MODULE TemporalPlace ----
\* An error in a temporal property, after which TLC evaluates once more on a set of states that it has gone through already. Whoever does that once more in between has to begin at its front.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1
VARIABLES n, f
Init == n \in 0..1 /\ f = [i \in 1..2 |-> 0]
Next == n' = n /\ f' = f
Spec == Init /\ [][Next]_<<n, f>> /\ WF_n(Next)
Late == \A j \in 1..2 : (f[j] = 3) ~> (f[n] = 0)
====
