---- MODULE SameVariableTwice ----
(* x stands for both variables of the instance. Under ENABLED they are two variables for TLC: a step can give each of them another value. *)
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
Up == x < 50 /\ x' = x + 1 /\ y' = y
Down == y < 9 /\ y' = y + 1 /\ x' = 0
Next == Up \/ Down
Spec == Init /\ [][Next]_<<x, y>>
H == INSTANCE SameVariableTwiceInner WITH a <- x, b <- x
P == H!Live
====
