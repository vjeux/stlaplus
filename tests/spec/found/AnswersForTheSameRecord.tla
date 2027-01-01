---- MODULE AnswersForTheSameRecord ----
\* The same record at two places of the arguments, or the same record in two of them: sorted at one place, it's sorted at the other one, too. And one that only looks the same.
EXTENDS Integers, Sequences, TLC, FiniteSets
VARIABLES n, out
Sorts(p, q) == IF p = [zz |-> 1, aa |-> 2] THEN q.zz ELSE q.zz + 1
In(p, q) == IF p.r = [zz |-> 1, aa |-> 2] THEN 1 ELSE 2
Inner(p) == CASE p.u = [zz |-> 1, aa |-> 2] -> 1 [] OTHER -> 3
R == [zz |-> 1, aa |-> 2]
Show(x) == ToString(x)
Init == n = 0 /\ out = <<>>
Next == /\ n < 9 /\ n' = n + 1
        /\ LET a == [zz |-> 1, aa |-> 2]
               b == [zz |-> 1, aa |-> 2]
               c == [r |-> a, t |-> a]
               d == [r |-> b, t |-> a]
               e == [u |-> a, w |-> b]
           IN out' = <<Sorts(b, a), Show(a), Show(b), Sorts(b, b), Show(b), In(c, 1), Show(a), Show(c), In(d, 1), Show(d), Inner(e), Show(e), DOMAIN a, Sorts(R, R), Show(R),
                 Sorts([zz |-> 1, aa |-> 2], a), Sorts([aa |-> 2, zz |-> 1], a), In([r |-> [zz |-> 1, aa |-> 2], t |-> 5], n % 2), In([r |-> [zz |-> 1, aa |-> 3], t |-> 5], n % 2)>>
====
