---- MODULE DeadlocksWhileOthersCount ----
\* With -continue: one deadlock, and each state takes a while. So when the deadlock has been printed, the other workers are in the middle of a state. TLC always ends with exit code 11. Here some runs ended with 255 for a while: one worker
\* had just seen that it should count its expressions when another one stopped that, and then it ended with an error of its own.
\* workers: 4 8
EXTENDS Integers
VARIABLES n, k
Work(x) == \A i \in 1..300 : \E j \in 1..3 : i + j # x
Init == n = 0 /\ k = 0
Next == n < 40 /\ (Work(n + k) = TRUE) /\ n' = n + 1 /\ (IF n < 2 THEN k' \in 0..20 ELSE k' = k /\ (n = 4 => k # 0))
====
