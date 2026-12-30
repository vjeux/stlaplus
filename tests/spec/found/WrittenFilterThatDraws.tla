---- MODULE WrittenFilterThatDraws ----
\* As WrittenFunctionThatDraws, with a filter over a set that TLC does not list: whoever looks for something in S works the condition out.
EXTENDS Integers, TLC
VARIABLE n
S == {x \in SUBSET (0..60) : x = {RandomElement(1..5)}}
Init == n = 0
Next == n' = (n + 1) % 7 /\ ((IF \E j \in 0..60 : {j} \in S THEN 1 ELSE 0) > 0 - 1 \/ n = 2)
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Pr == (n = 1) ~> (n = 4 /\ (IF \E j \in 0..60 : {j} \in S THEN 1 ELSE 0) > 0)
====
