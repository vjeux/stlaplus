---- MODULE AnswerWithAConstantThatStandsForOne ----
\* The configuration puts Op in place of C, so TLC works the text of Op out each time that somebody asks for C, although Op has a value of its own. Op goes through U in the order in which TLC keeps it, and in the third state somebody sorts U. So D(1) gives 312 before that, and 123 from then on.
EXTENDS Integers, Sequences, FiniteSetsExt
CONSTANT C
VARIABLES n, out
U == UNION {{3, 0}, 1..2}
Op == FoldSet(LAMBDA i, acc : 10 * acc + i, 0, U)
D(k) == IF k > 0 /\ k < 10 /\ k # 7 /\ k # 8 THEN C + 0 * k ELSE 0
Init == n = 0 /\ out = <<D(1)>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<IF n = 2 THEN U = {0, 1, 2, 3} ELSE n = 0, D(1), D(1), C, Op>>
====
