---- MODULE ShownByAnOperatorOfAnInstance ----
\* An INSTANCE puts ToString in place of a constant operator, and f in place of a constant.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, k, f, out
Names == [a |-> 0, b |-> 0]
I == INSTANCE ShownByAnOperatorOfAnInstancea WITH Op <- ToString, c <- f
A(j) == ([a |-> 1, b |-> j] :> 7)
B(j) == ([b |-> j, a |-> 1] :> 7)
Text == CASE k = 0 -> "([a |-> 1, b |-> 0] :> 7)" [] k = 1 -> "([a |-> 1, b |-> 1] :> 7)" [] OTHER -> "([a |-> 1, b |-> 2] :> 7)"
Init == x = 0 /\ y = 0 /\ k = 0 /\ f = A(0) /\ out = TRUE
Next == /\ x' = (IF x < 1500 THEN x + 1 ELSE 0) /\ y' \in 0..1 /\ k' = x % 3
        /\ f' = (IF y' = 0 THEN A(x % 3) ELSE B(x % 3))
        /\ out' = (x % 7 # 3 \/ I!Text = Text)
View == <<x, y, k, out>>
====
