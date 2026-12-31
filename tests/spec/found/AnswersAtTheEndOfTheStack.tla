---- MODULE AnswersAtTheEndOfTheStack ----
\* The recursion is far too deep for the stack, in TLC and here. The evaluator once kept answers of definitions, and a known one could have saved the run. It keeps none any more, so only the full stack itself is tested.
EXTENDS Integers, FiniteSets
VARIABLES x, out
RECURSIVE Sum(_, _)
Sum(n, s) == IF n = 0 THEN Cardinality({i \in s : \E j \in s : j > i}) ELSE Sum(n - 1, s)
Mid(s) == {i \in s : Sum(2500, s) >= i}
RECURSIVE Under(_)
Under(n) == IF n = 0 THEN Mid(0..1) = {0, 1} ELSE Under(n - 1) /\ TRUE
Asked(z) == <<Sum(2500, 0..1), Mid(0..1), Mid(0..1), Under(IF z < 2 THEN z ELSE 1000000)>>
Init == x = 0 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ out' = Asked(x)
====
