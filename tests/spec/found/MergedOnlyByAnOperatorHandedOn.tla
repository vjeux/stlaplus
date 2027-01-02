---- MODULE MergedOnlyByAnOperatorHandedOn ----
\* Only `@@` makes a record whose fields stand in another order than TLC has them, and it is handed on as an operator: no record in the text shows that.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, k, f, out
Names == <<"a", "b">>
Join2(Op(_, _), p, q) == Op(p, q)
A(j) == [a |-> 1, b |-> j] :> 7
B(j) == Join2(@@, "b" :> j, "a" :> 1) :> 7
Text == CASE k = 0 -> "([a |-> 1, b |-> 0] :> 7)" [] k = 1 -> "([a |-> 1, b |-> 1] :> 7)" [] OTHER -> "([a |-> 1, b |-> 2] :> 7)"
Init == x = 0 /\ y = 0 /\ k = 0 /\ f = A(0) /\ out = TRUE
Next == /\ x' = (IF x < 1500 THEN x + 1 ELSE 0) /\ y' \in 0..1 /\ k' = x % 3
        /\ f' = (IF y' = 0 THEN A(x % 3) ELSE B(x % 3))
        /\ out' = (x % 7 # 3 \/ ToString(f) = Text)
View == <<x, y, k, out>>
====
