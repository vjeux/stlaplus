---- MODULE EnabledWithAFullWord ----
\* Both numbers need 32 bits, because they begin below 0. So together they fill a word of the state, and in the last state that word is a negative number. Next is not enabled there, and no step leads out of it. So the behavior may stay there, and P does not hold.
EXTENDS Integers
VARIABLES a, b
Init == a = -2000000000 /\ b = -2000000000
Next == a < 2000000000 /\ a' = a + 200000000 /\ b' = b + 200000000
Spec == Init /\ [][Next]_<<a, b>> /\ WF_<<a, b>>(Next)
P == <>(a = 5)
====
