---- MODULE WideRange ----
EXTENDS Integers, FiniteSets
\* Sets with more numbers than TLC can count, as values: in a set, in a record, compared with others.
VARIABLES x, s, r
All == 0..2147483647
Most == -2147483647..2147483647
Init == x = 0 /\ s = All /\ r = [a |-> 1..3]
Next == \/ x < 40 /\ x' = x + 1 /\ s' = (IF x % 3 = 0 THEN Most ELSE IF x % 3 = 1 THEN All ELSE x..x + 2) /\ r' = [a |-> IF x % 2 = 0 THEN {x, x + 1} ELSE x..x + 1]
        \/ x > 0 /\ x' = x - 1 /\ s' = r.a /\ r' = [a |-> s]
Inv == /\ x \in All /\ x \in Most
       /\ x % 3 = 1 => 5 \in s \/ 5 \notin s
       /\ (x + 1) \in s => (x + 1) \in Most
Small == s \in {All, Most, 0..1} => 1 \in s
====
