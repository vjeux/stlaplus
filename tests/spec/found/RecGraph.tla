---- MODULE RecGraph ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, vs, es, log
V == {<<p, r>> : p \in {"a", "b"}, r \in 1..3}
Kids(g, v) == {c \in g[1] : <<v, c>> \in g[2]}
RECURSIVE Below(_, _)
Below(g, s) == IF s = {} THEN {} ELSE LET k == {c \in g[1] : \E v \in s : <<v, c>> \in g[2]} IN k \cup Below(g, k)
Sub(g, s) == LET t == Below(g, s) \cup s IN <<t, {e \in g[2] : e[1] \in t}>>
RECURSIVE Order(_)
Order(s) == IF s = {} THEN <<>> ELSE LET e == CHOOSE e \in s : TRUE IN Append(Order(s \ {e}), e)
RECURSIVE Line(_, _)
Line(g, l) == IF g[1] = {} \/ Kids(g, l) = {} THEN <<l>> ELSE LET k == CHOOSE k \in Kids(g, l) : \A j \in Kids(g, l) : j[1] = k[1] \/ k[1] = "a" IN Line(Sub(g, {k}), k) \o Order(Kids(g, l) \ {k}) \o <<l>>
Init == n = 0 /\ vs = {} /\ es = {} /\ log = <<>>
Next == \/ \E v \in V \ vs : \E t \in SUBSET {u \in vs : u[2] = v[2] - 1} : n' = n + 1 /\ vs' = vs \cup {v} /\ es' = es \cup {<<v, u>> : u \in t} /\ log' = IF v[2] = 3 THEN Line(<<vs', es'>>, v) ELSE log
Inv == Cardinality(vs) < 5 \/ PrintT(<<log, {<<v, Below(<<vs, es>>, {v})>> : v \in {x \in vs : x[2] = 3}}>>)
====
