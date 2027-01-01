---- MODULE AnswersThatCount ----
\* D is asked for the same thing in each state, and most of what TLC's evaluator works out is in there. An answer that is there already counts as many expressions as if it had been worked out: how many there were decides when there is code.
\* count: work: 122095 expressions, a budget of 57800
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, out
D(p) == LET k == p IN Cardinality({i \in 1..200 : \A j \in 1..20 : i + j > k})
Init == n = 0 /\ out = 0
Next == /\ n < 3000 /\ n' = n + 1
        /\ \E one \in {1} : out' = D(one) + n
====
