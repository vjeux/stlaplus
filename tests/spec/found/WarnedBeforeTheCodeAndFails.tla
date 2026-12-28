---- MODULE WarnedBeforeTheCodeAndFails ----
\* The same, and the 501st state is an error: the second warning came in front of that.
\* warnings
\* compiler: -Dstla.compile.first=400
EXTENDS Integers, TLC
VARIABLE n
Init == n \in 0..600 /\ (n # 4 \/ [[z \in {1} |-> n] EXCEPT ![7] = 1][1] = n) /\ (n # 500 \/ 1 \div (n - 500) = 1)
Next == n < 0 /\ n' = n
Inv == n >= 0
====
