---- MODULE ConstantInAnErrorOfAnInvariant ----
EXTENDS Integers, Sequences, TLC
CONSTANT KC
Kd == (CHOOSE x \in {<<>>} : TRUE)
VARIABLES n
Init == n = 0
Next == n < 5 /\ n' = n + 1 /\ KC[<<1, 1>>] = 1
====
