---- MODULE SelfAhead ----
(* Before the search, the analysis finds which values each variable can have. While it looks at an operator that uses itself, a call of it only gives what is known so far, at first nothing. What follows from that must not be kept for the next round:
   else it looks here as if log always stays empty. The search is right with that, too, but then the form of log grows with each length, and all code is made again each time. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, vs, es, log
\* form of log: any
Round(v) == IF v = <<>> THEN 0 ELSE v[2]
Leader(r) == ((r - 1) % 2) + 1
LeaderVertex(r) == IF r > 0 THEN <<Leader(r), r>> ELSE <<>>
IsLeader(v) == LeaderVertex(Round(v)) = v
Max(S) == CHOOSE x \in S : \A y \in S : y <= x
Vertices(d) == d[1]
Edges(d) == d[2]
Prev(d, r) == CHOOSE l \in Vertices(d) : IsLeader(l) /\ Round(l) = Max({Round(l2) : l2 \in {l2 \in Vertices(d) : IsLeader(l2) /\ Round(l2) < r}})
RECURSIVE Desc(_, _), Order(_), Lin(_, _)
Desc(dag, v) == IF v = {} THEN {} ELSE LET ch == {c \in Vertices(dag) : \E w \in v : <<w, c>> \in Edges(dag)} IN ch \cup Desc(dag, ch)
SubDag(dag, v) == LET vs2 == Desc(dag, v) \cup v  es2 == {e \in Edges(dag) : e[1] \in vs2} IN <<vs2, es2>>
Order(S) == IF S = {} THEN <<>> ELSE LET e == CHOOSE e \in S : TRUE IN Append(Order(S \ {e}), e)
Lin(dag, l) == IF Vertices(dag) = {<<>>} THEN <<>>
               ELSE LET dagOfL == SubDag(dag, {l})  prevL == Prev(dagOfL, Round(l))  dagOfPrev == SubDag(dag, {prevL})  rem == Vertices(dagOfL) \ Vertices(dagOfPrev)
                    IN Lin(dagOfPrev, prevL) \o Order(rem \ {l}) \o <<l>>
Init == n = 0 /\ vs = {<<>>} /\ es = {} /\ log = <<>>
Next == /\ n < 6 /\ n' = n + 1 /\ vs' = vs \cup {<<1, n + 1>>, <<2, n + 1>>}
        /\ \E to \in {t \in SUBSET {y \in vs : Round(y) = n} : LeaderVertex(n) \in t} : es' = es \cup {<<<<a, n + 1>>, x>> : a \in 1..2, x \in to}
        /\ log' = (IF n > 1 THEN Lin(<<vs, es>>, LeaderVertex(n)) ELSE log)
====
