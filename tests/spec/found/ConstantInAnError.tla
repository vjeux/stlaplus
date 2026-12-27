---- MODULE ConstantInAnError ----
EXTENDS Integers, Sequences, TLC
CONSTANT KC
Kd == <<3, 1>>
VARIABLES n
Init == n = 0
Next == n < 5 /\ n' = n + 1 /\ KC[7] = 1
====
