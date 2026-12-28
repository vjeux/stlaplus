---- MODULE WarnedBeforeTheCode ----
\* TLC's evaluator warns for the 5th of 601 initial states, and after 400 of them it is time for code. That stops at the warning, and TLC began again from the first state: so the warning came a second time.
\* warnings
\* compiler: -Dstla.compile.first=400
EXTENDS Integers, TLC
VARIABLE n
Init == n \in 0..600 /\ (n # 4 \/ [[z \in {1} |-> n] EXCEPT ![7] = 1][1] = n)
Next == n < 0 /\ n' = n
Inv == n >= 0
====
