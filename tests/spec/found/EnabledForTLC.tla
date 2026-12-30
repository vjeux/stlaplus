---- MODULE EnabledForTLC ----
\* Shapes of ENABLED in an instance that puts something in place of its variables, for which the compiler has no code: each has something in one place that TLC reads in another way than the code would.
EXTENDS Integers, Sequences
VARIABLES v, w, n, out
J == INSTANCE EnabledForTLCInst WITH v <- w, w <- v
I == (n \div 13) % 6
K == IF (n \div 13) % 4 < 2 THEN 2 ELSE 5
Init == v \in {5, 2} /\ w \in {2, 1} /\ n = 0 /\ out = TRUE
Step(i) == n < 156 /\ n % 13 = i /\ n' = n + 1 /\ UNCHANGED <<v, w>>
Next == \/ Step(0) /\ out' = J!If(I, K)
        \/ Step(1) /\ out' = J!Implies(I, K)
        \/ Step(2) /\ out' = J!Cases(I, K)
        \/ Step(3) /\ out' = J!Set(I, K)
        \/ Step(4) /\ out' = J!Value(I, K)
        \/ Step(5) /\ out' = J!Member(I, K)
        \/ Step(6) /\ out' = J!Left(I, K)
        \/ Step(7) /\ out' = J!Same(I, K)
        \/ Step(8) /\ out' = J!Square(I, K)
        \/ Step(9) /\ out' = J!Angle(I, K)
        \/ Step(10) /\ out' = J!Inner(I, K)
        \/ Step(11) /\ out' = J!Stay(I, K)
        \/ Step(12) /\ out' = J!Both(I, K)
====
