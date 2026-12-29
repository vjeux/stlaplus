---- MODULE EnabledInAnInstance ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* Inside of ENABLED, a' in the inner module is a variable of its own, although the instance puts {n} in its place. The step gives it two or three members, so their sum is not n'. With {n'} it would be, and there would be no next state. The sum needs TLC's evaluator, because its definition uses itself.
EXTENDS Integers, FiniteSets
---- MODULE Inner ----
EXTENDS Integers
VARIABLES a, n
RECURSIVE Sum(_)
Sum(s) == IF s = {} THEN 0 ELSE LET x == CHOOSE y \in s : TRUE IN x + Sum(s \ {x})
All == Sum(a)
Step == /\ n' = n + 5
        /\ a' = {2, 3, n % 7}
        /\ All' # n'
Can == ENABLED Step
====
VARIABLES n, k
I == INSTANCE Inner WITH a <- {n}
Init == n = 0 /\ k = 0
Next == n < 60 /\ n' = n + 1 /\ k' = (IF I!Can THEN k + 1 ELSE k)
====
