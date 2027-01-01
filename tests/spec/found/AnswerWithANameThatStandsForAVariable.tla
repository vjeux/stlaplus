---- MODULE AnswerWithANameThatStandsForAVariable ----
\* The configuration puts a definition that reads the state in place of Plain. So D(1) is another value in each state.
EXTENDS Integers
VARIABLES n, out
Plain(k) == k + 1
Reads(k) == k + 10 * n
D(k) == IF k > 0 /\ k < 10 /\ k # 7 /\ k # 8 THEN Plain(k) + 0 * k ELSE 0
Init == n = 0 /\ out = <<D(1)>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), Plain(1)>>
====
