---- MODULE TheoremThatPrints ----
\* A state predicate in a temporal formula is worked out once for each state (`Once`), but only if nobody can notice that. Here somebody can: the formula of the theorem prints, and TLC prints it each time.
EXTENDS Integers, TLC
---- MODULE Inner ----
EXTENDS Integers, TLC
CONSTANT c
THEOREM Says == PrintT(<<"fair", c>>)
====
VARIABLE x
I(p) == INSTANCE Inner WITH c <- p
P == x > 2 /\ I(x)!Says
Init == x = 0
Next == x < 5 /\ x' = x + 1
Spec == Init /\ [][Next]_x /\ WF_x(Next)
Live == <>P
Often == []<>(P \/ x = 5)
====
