---- MODULE FairnessSortsWhatItShowsLater ----
\* The view hides v, so nothing sorts the fields of the record before the fairness condition makes a text of it. `<<A>>_v` compares v behind that. TLC asks once more for the next step from the same state, and finds another text then. Here the first answer was kept. In which order TLC asks depends on the fingerprints: with 72 of its
\* 131 functions the property is violated, with the others it isn't. `Prints.java` tries them all.
\* tlc: -fp 3
EXTENDS Integers, TLC
Names == [a |-> 0, b |-> 0]
VARIABLES v, n
Init == n = 0 /\ v = ([b |-> 0, a |-> 1] :> 7)
Next == v' = ([b |-> n + 1, a |-> 1] :> 7) /\ n' = (n + 1) % 2
View == n
Spec == Init /\ [][Next]_<<v, n>> /\ WF_<<v, n>>(Next /\ ToString(v) # ToString([a |-> 1, b |-> n] :> 7))
Prop == <>(n = 1)
====
