---- MODULE PropertyOfTheNextStateHandedOn ----
\* The same, but the definition with the prime is handed on to another one as an operator. TLC's own bound for a level doesn't look at that.
EXTENDS Naturals
VARIABLES x, y, out
Apply(Op(_), v) == Op(v) /\ x >= 0
Act(q) == q = 1
Really(q) == y' = q
Now == Apply(Act, 1)
Init == x = 0 /\ y = 0 /\ out = 0
Next == x' = (IF x < 500 THEN x + 1 ELSE 0) /\ y' \in 0..1 /\ out' = 0
Spec == Init /\ [][Next]_<<x, y, out>> /\ WF_<<x, y, out>>(Next)
Goal == []<>Now
====
