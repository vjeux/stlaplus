---- MODULE AllStrings ----
\* STRING is a set that TLC never lists. Whether a value is in it goes by its kind alone: a string is, a model value is not, and anything else is an error.
EXTENDS Naturals, FiniteSets
CONSTANT m
VARIABLES last, rec, f, n
vars == <<last, rec, f, n>>
Name(k) == IF k = 0 THEN "zero" ELSE IF k = 1 THEN "one" ELSE "more"
Init == last = "Init" /\ rec = [name |-> "a", other |-> m] /\ f = [i \in 1..2 |-> "x"] /\ n = 0
Next == \/ /\ n < 60 /\ n' = n + 1 /\ last' = Name(n % 3) /\ rec' = [rec EXCEPT !.name = Name(n % 2)] /\ f' = [f EXCEPT ![1 + (n % 2)] = Name(n % 3)]
        \/ /\ n = 60 /\ UNCHANGED vars
Spec == Init /\ [][Next]_vars
Type == /\ last \in STRING /\ rec.name \in STRING /\ rec.other \notin STRING /\ rec \in [name : STRING, other : {m}] /\ f \in [1..2 -> STRING]
        /\ {last, f[1]} \subseteq STRING /\ (n < 40 \/ last \in STRING \ {"none"})
\* A number: TLC fails here, in state 51.
Wrong == n < 50 \/ (IF n = 50 THEN n ELSE last) \in STRING
====
