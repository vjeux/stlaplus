---- MODULE LevelsOfAnArgument ----
(* TLC puts the body of Often where it is called, but not that of Same, which is recursive: it asks for the level of `Same(1, a)`. By itself, that is the level of x. But here `a` stands for an action, so TLC has to look at what the name stands for: an action can only be checked where two states are known. *)
EXTENDS Naturals
VARIABLE x
Init == x = 0
Next == x' = (x + 1) % 3
Spec == Init /\ [][Next]_x /\ WF_x(Next)
RECURSIVE Same(_, _)
Same(n, a) == IF n = 0 THEN a /\ x < 9 ELSE Same(n - 1, a)
Often(a) == []<>Same(1, a)
Live == Often(x' = x + 1) /\ Often(x = 1)
====
