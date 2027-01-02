---- MODULE HiddenToJsonByAName ----
\* ToJson of a hidden value, by a name. The set DOMAIN f has one record, and it stands there as it was written.
EXTENDS Naturals, Sequences, FiniteSets, TLC, Json
VARIABLES x, y, f, g, out
Names == [a |-> 0, b |-> 0]
J(v) == ToJson(v)
A(j) == ([a |-> 1, b |-> j] :> 7)
B(j) == ([b |-> j, a |-> 1] :> 7)
Init == x = 0 /\ y = 0 /\ f = A(0) /\ g = 0 /\ out = 0
Next == x' = (IF x < 1500 THEN x + 1 ELSE 0) /\ y' \in 0..1 /\ f' = (IF y' = 0 THEN A(x % 3) ELSE B(x % 3)) /\ g' = 0 /\ out' = (x % 7 # 3 \/ J(CHOOSE r \in DOMAIN f : TRUE) = J([a |-> 1, b |-> 0]))
View == <<x, y, out>>
====
