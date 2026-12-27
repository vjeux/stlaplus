---- MODULE FormsOfNames ----
\* form of x: (3 x 0..5)
\* form of y: (3 x 0..7)
\* form of z: (3 x 0..3)
\* form of u: 0..95
\* form of v: 0..95
\* form of w: 0..95
\* form of s: bits 2
\* form of t: 0..95
\* form of a: 0..95
\* form of b: 0..95
\* A condition on a name limits what it stands for, as long as the condition holds: n in a LET, k as an argument, and @. It does not hold any more behind the disjunction in Free, in the other part of an IF, a disjunction or CASE, behind a filter,
\* and in the other parts of Next, which have the name n around them, too.
EXTENDS Integers
VARIABLES x, y, z, u, v, w, s, t, a, b
rest == <<v, w, s, t, a, b>>
Init == x = [p \in 1..3 |-> 0] /\ y = [p \in 1..3 |-> 0] /\ z = [p \in 1..3 |-> 0] /\ u = 0 /\ v = 0 /\ w = 0 /\ s = {} /\ t = 0 /\ a = 0 /\ b = 0
Up(k, p) == k < 8 /\ y' = [y EXCEPT ![p] = k] /\ UNCHANGED <<x, z, u, rest>>
Free == LET m == u + 1 IN (m < 4 \/ u # 90) /\ u < 90 + x[1] /\ u' = m /\ UNCHANGED <<x, y, z, rest>>
If == LET m == u + 0 IN v' = IF m < 3 THEN 0 ELSE m
Or == LET m == u + 0 IN (m < 3 /\ w' = 1) \/ (m >= 3 /\ w' = m)
Set == LET m == u + 0 IN s' = {i \in 1..3 : m < 3 /\ i < 3} /\ t' = m
Case == LET m == u + 0 IN a' = CASE m < 3 -> 1 [] m > 5 -> m [] OTHER -> 2
Same == x[1] = 0 /\ y[1] = 0 /\ z[1] = 0 /\ UNCHANGED <<x, y, z, u>>
Next == \/ \E p \in 1..3 : LET n == x[p] + 1 IN n <= 5 /\ x' = [x EXCEPT ![p] = n] /\ UNCHANGED <<y, z, u, rest>>
        \/ \E p \in 1..3 : Up(y[p] + x[1] + 1, p)
        \/ \E p \in 1..3 : z' = [z EXCEPT ![p] = IF @ < 3 THEN @ + 1 ELSE 0] /\ UNCHANGED <<x, y, u, rest>>
        \/ Free
        \/ Same /\ If /\ UNCHANGED <<w, s, t, a, b>>
        \/ Same /\ Or /\ UNCHANGED <<v, s, t, a, b>>
        \/ Same /\ Set /\ UNCHANGED <<v, w, a, b>>
        \/ Same /\ Case /\ UNCHANGED <<v, w, s, t, b>>
        \/ LET n == u + 0 IN ((n < 3 /\ b' = 1) \/ (n >= 3 /\ b' = n)) /\ Same /\ UNCHANGED <<v, w, s, t, a>>
Few == x[1] + x[2] + x[3] + y[1] + y[2] + y[3] + z[1] + z[2] + z[3] + u + v + w + t + a + b < 5
====
