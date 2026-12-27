---- MODULE ConstantByItsDomain ----
EXTENDS Integers, Sequences, TLC
CONSTANT KC
Kd == [a \in 1..2, b \in {1} |-> a]
VARIABLES n, o
Init == n = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ o' = 0
Inv == n > 5 => [x |-> 1] \notin DOMAIN <<KC>>[1]
====
