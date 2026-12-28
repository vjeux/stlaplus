---- MODULE TraceOfValuesNotListed ----
\* The states of a trace are written down as TLC prints them, and once more for the module that shows the trace. What is listed and sorted has the same text at both times. The others keep the text that they had: with a VIEW, nobody lists or sorts what is in a state until Inv does it in the last one.
EXTENDS Integers, FiniteSets, Sequences
CONSTANT m
VARIABLES n, f, s, r
Init == n = 0 /\ f = [x \in {3, 1, 2} |-> x] /\ s = {{3, 1}, {2}} /\ r = [b |-> {2, 1}, a |-> <<>>]
Next == n < 4 /\ n' = n + 1 /\ f' = [x \in {5, 4} |-> {x, n}] /\ s' = {{n + 9, 3 - n}, UNION {{n + 7, 1}, {5}}} /\ r' = [b |-> {x \in {9, 7, 8} : x > n}, a |-> [y \in 1..2 |-> {y + 5, n, y}]]
Inv == n < 3 \/ Cardinality(r.b) = 0 \/ {m} \in s
Look == n
====
