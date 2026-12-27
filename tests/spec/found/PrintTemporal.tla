---- MODULE PrintTemporal ----
\* A temporal property that prints, and then fails. TLC evaluates it twice, so there are two lines. Nobody may evaluate it once more to find out more about the error.
EXTENDS Integers, TLC
VARIABLES n, s, b
D == {1, 2}
Init == n = 0 /\ s = {} /\ b = D
Next == n < 60 /\ n' = n + 1 /\ UNCHANGED <<s, b>>
Spec == Init /\ [][Next]_<<n, s, b>> /\ WF_n(Next)
Late == <>(n > 50 /\ PrintT(<<"looks", n>>) /\ (b \cup {"a"}) = {})
====
