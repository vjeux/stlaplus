---- MODULE PropertyOfTheNextStateByTheConfiguration ----
\* Now is a state as it was written, but the configuration puts one with a prime in its place. So its value isn't the same for all steps from a state, and nobody may keep it for that state.
EXTENDS Naturals
VARIABLES x, y, out
Now == y = 1
Really == y' = 1
Init == x = 0 /\ y = 0 /\ out = 0
Next == x' = (IF x < 500 THEN x + 1 ELSE 0) /\ y' \in 0..1 /\ out' = 0
Spec == Init /\ [][Next]_<<x, y, out>> /\ WF_<<x, y, out>>(Next)
Goal == []<>Now
====
