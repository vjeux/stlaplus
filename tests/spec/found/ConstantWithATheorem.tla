---- MODULE ConstantWithATheorem ----
\* TLC works out a constant that the configuration replaces by an operator each time that somebody asks for it. Here that is done once if nobody can notice (`Steady`). The theorem in it prints, so somebody can.
EXTENDS Integers, TLC
CONSTANT C
VARIABLE x
THEOREM Says == PrintT("worked out")
Op == IF Says THEN 3 ELSE 4
Init == x = 0
Next == x < C /\ x' = x + 1
====
