---- MODULE LinkedInEveryWay ----
\* P /\ Q, P \/ Q, P => Q and ~P as a value, as a condition, in each other and in a list, where P only has to be looked up, or has to be worked out, or is a name with TRUE or FALSE, and the same for Q. Q is only asked for if P doesn't settle it: else it would fail.
EXTENDS Integers, Sequences
VARIABLES n, out
Work(x) == Len(SubSeq(<<1, 2, 3, 4>>, 1, x)) = 2
Fail(x) == <<TRUE>>[x + 5]
Four(p, x, y) == <<x = y /\ p, x = y \/ p, x = y => p, ~(x = y), p /\ x < y, p \/ x < y, p => x < y, ~p>>
When(p, x, y) == <<IF x = y /\ p THEN 1 ELSE 2, IF x = y \/ p THEN 1 ELSE 2, IF x = y => p THEN 1 ELSE 2, IF ~(x = y) THEN 1 ELSE 2, IF p /\ x < y THEN 1 ELSE 2, IF p \/ x < y THEN 1 ELSE 2, IF p => x < y THEN 1 ELSE 2, IF ~p THEN 1 ELSE 2>>
Worked(x, y) == <<Work(x) /\ x = y, Work(x) \/ x = y, Work(x) => x = y, x = y /\ Work(x), x = y \/ Work(x), x = y => Work(x), IF Work(x) => x = y THEN 1 ELSE 2, IF x = y => Work(y) THEN 1 ELSE 2, IF x # y /\ Work(y) THEN 1 ELSE 2, ~Work(x)>>
Not(x) == <<x # x /\ Fail(x), x = x \/ Fail(x), x # x => Fail(x), IF x # x /\ Fail(x) THEN 1 ELSE 2, IF x = x \/ Fail(x) THEN 1 ELSE 2, IF x # x => Fail(x) THEN 1 ELSE 2>>
Deep(x, y) == <<(x = y /\ x < 2) \/ (y > 1 => x # 1), ~(x = y /\ ~(y = 2 \/ x = 0)), (x = 1 => (y = 2 => (x < y /\ ~(x = y)))), IF (x = y => y = 1) /\ (x # y \/ Work(x)) THEN "a" ELSE "b">>
Listed(x, y) == IF /\ x # y => Work(y)
                   /\ \/ x = y
                      \/ x < y /\ y = 2
                      \/ ~(x < y)
                THEN 1 ELSE 2
All(x, y) == <<Four(TRUE, x, y), Four(FALSE, x, y), Four(x < 2, x, y), When(TRUE, x, y), When(FALSE, x, y), When(y > 1, x, y), Worked(x, y), Not(x), Deep(x, y), Listed(x, y)>>
Init == n = 0 /\ out = <<>>
Next == n < 9 /\ n' = n + 1 /\ out' = All(n \div 3, n % 3)
====
