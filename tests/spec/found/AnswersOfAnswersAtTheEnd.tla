---- MODULE AnswersOfAnswersAtTheEnd ----
\* The same for an answer that was made from another one that was known by then.
EXTENDS Integers, FiniteSets
VARIABLES x, out
RECURSIVE Sum(_, _)
Sum(n, s) == IF n = 0 THEN Cardinality({i \in s : \E j \in s : j > i}) ELSE Sum(n - 1, s)
Low(s) == {i \in s : \E j \in s : Sum(2500, s) = j}
Mid(s) == {i \in s : \E j \in s : j \in Low(s)}
RECURSIVE Under(_)
Under(n) == IF n = 0 THEN Mid(0..1) = {0, 1} ELSE Under(n - 1) /\ TRUE
Asked(z) == <<Low(0..1), Mid(0..1), Mid(0..1), Under(IF z < 2 THEN z ELSE 61500)>>
Init == x = 0 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ out' = Asked(x)
====
