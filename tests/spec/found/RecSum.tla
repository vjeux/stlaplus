---- MODULE RecSum ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, f, q
RECURSIVE Sum(_, _)
Sum(g, t) == IF t = {} THEN 0 ELSE LET x == CHOOSE x \in t : TRUE IN g[x] + Sum(g, t \ {x})
RECURSIVE Fold(_, _, _)
Fold(Op(_, _), e, t) == IF t = {} THEN e ELSE LET x == CHOOSE x \in t : \A y \in t : x <= y IN Fold(Op, Op(e, x), t \ {x})
RECURSIVE Even(_), Odd(_)
Even(t) == IF t = {} THEN TRUE ELSE Odd(t \ {CHOOSE x \in t : TRUE})
Odd(t) == IF t = {} THEN FALSE ELSE Even(t \ {CHOOSE x \in t : TRUE})
RECURSIVE Rev(_)
Rev(z) == IF z = <<>> THEN <<>> ELSE Append(Rev(Tail(z)), Head(z))
Count(k) == LET RECURSIVE C(_)
                C(t) == IF t = {} THEN k ELSE LET x == CHOOSE x \in t : TRUE IN C(t \ {x}) + (IF x > k THEN f[x] ELSE 1)
            IN C(s)
RECURSIVE Reach(_)
Reach(x) == IF x \notin s THEN {x} ELSE {x} \cup Reach(f[x] + x + 1)
RECURSIVE Gcd(_, _)
Gcd(x, y) == IF y = 0 THEN x ELSE Gcd(y, x % y)
Plus(x, y) == x + y
Init == n = 0 /\ s = {} /\ f = [x \in 0..5 |-> 0] /\ q = <<>>
Next == \E x \in 0..5 : n < 5 /\ n' = n + 1 /\ s' = (IF x \in s THEN s \ {x} ELSE s \cup {x}) /\ f' = [f EXCEPT ![x] = (@ + Sum(f, s) + 1) % 3] /\ q' = IF Even(s') THEN Append(q, x) ELSE Rev(q)
Inv == n < 3 \/ PrintT(<<n, s, f, q, Sum(f, s), Fold(Plus, 0, s), Fold(LAMBDA p, r : p + f[r] * r, 1, s), Even(s), Rev(q), Count(2), Reach(1), Gcd(n * 6, 4 + Sum(f, s))>>)
====
