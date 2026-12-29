---- MODULE AnswersThatAreApplied ----
\* Who applies a function gets it as it was written, without a list, also if its values are known: the text of the error shows it.
EXTENDS Integers
VARIABLES x, out
F(n) == [i \in 0..n |-> \A j \in 0..n : \E k \in 0..1 : j + k >= i]
Each(n) == <<F(n), F(n)[0], F(n)[n], F(n)>>
Late(n) == IF n = 3 THEN F(n)[7] ELSE Each(n)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = IF x = 2 THEN <<Each(3), Late(3)>> ELSE Late(x)
====
