---- MODULE QuietThroughAnother ----
\* Outer never prints itself: the definition that it asks does, two calls further down.
EXTENDS Integers, Sequences, FiniteSets, TLC
Inner(k) == IF PrintT(<<"inner", k>>) THEN k + 1 ELSE 0
Middle(k) == {Inner(i) : i \in {k}} \cup {k}
Outer(k) == IF k > 0 /\ k < 9 THEN Cardinality(Middle(k)) ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Outer(1), Outer(1), Q(4), Q(4)>>
====
