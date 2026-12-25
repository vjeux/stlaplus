---- MODULE ForbiddenStepInCircle ----
(* From some time on only Up, and Skip again and again: no behavior does that. But Skip leads from one state of the circle that Up makes to another one. *)
EXTENDS Naturals
VARIABLE n
Init == n = 0
Up == n' = (n + 1) % 400
Skip == n = 1 /\ n' = 3
Next == Up \/ Skip
Spec == Init /\ [][Next]_n
P == ~(<>[][Up]_n /\ []<><<Skip>>_n)
====
