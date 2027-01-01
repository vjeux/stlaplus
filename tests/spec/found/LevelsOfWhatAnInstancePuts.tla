---- MODULE LevelsOfWhatAnInstancePuts ----
(* I!Apply calls Uses while an action stands for D there. Uses belongs to this module, where D is a constant, but TLC finds the action for it all the same when it asks for the level of Uses. So names of arguments are not enough here: whoever asks has to hear of constants, too. *)
EXTENDS LevelsOfWhatAnInstancePutsA, LevelsOfWhatAnInstancePutsB
RECURSIVE Uses(_)
Uses(n) == IF n = 0 THEN D /\ x < 9 ELSE Uses(n - 1)
Init == x = 0
Next == x' = (x + 1) % 3
Spec == Init /\ [][Next]_x /\ WF_x(Next)
Live == []<>I!Apply(Uses, 1)
====
