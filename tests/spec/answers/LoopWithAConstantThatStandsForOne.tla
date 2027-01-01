---- MODULE LoopWithAConstantThatStandsForOne ----
\* The same for a loop, which keeps its value by what it reads. This one reads nothing but C, and the first number of C is 3 before U is sorted, and 1 from then on. D has too many arguments to keep anything itself.
EXTENDS Integers, Sequences, FiniteSetsExt
CONSTANT C
VARIABLES n, out
U == UNION {{3, 0}, 1..2}
Op == FoldSet(LAMBDA i, acc : 10 * acc + i, 0, U)
D(a, b, c, d) == <<a, b, c, d, {i \in 1..9 : C \div 100 = i}>>
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<IF n = 2 THEN U = {0, 1, 2, 3} ELSE n = 0, D(1, 2, 3, n), D(1, 2, 3, n), C>>
====
