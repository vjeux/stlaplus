---- MODULE KeptAlways ----
\* With a temporal property, the store needs all states from the first one on, also those with a set that TLC keeps as it was written. The filter is one with a condition on the state.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f, g
Init == n = 0 /\ f = [a : {2, 1}, b : {"x"}] /\ g = {e \in {1, 2} \X {3, 4} : e[1] + e[2] # 5}
Next == n' = (n + 1) % 700 /\ g' = g /\ f' = (IF n = 300 THEN [a : {1, 2}, b : {"x"}] ELSE f)
Spec == Init /\ [][Next]_<<n, f, g>> /\ WF_n(Next)
Ends == []<>(n = 699 /\ f = [a : 1..2, b : {"x"}] /\ Cardinality(g) = 2)
Never == <>[](n = 5)
====
