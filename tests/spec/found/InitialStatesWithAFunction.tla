---- MODULE InitialStatesWithAFunction ----
\* The operator that uses itself becomes a function of the code. When there was no more room for initial states, the code began again from the start if nothing in it looks into a table. So the first 1,024 were counted twice, and with more than fit in there, it never came to its end.
\* compiler: -Dstla.compile.start.room=3000
EXTENDS Integers
VARIABLES n, a
RECURSIVE Sum(_)
Sum(x) == IF x <= 0 THEN 0 ELSE x + Sum(x - 1)
Init == n \in 0..38 /\ a \in 0..99 /\ Sum(n) >= n
Next == FALSE /\ UNCHANGED <<n, a>>
====
