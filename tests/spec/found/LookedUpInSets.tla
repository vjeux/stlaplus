---- MODULE LookedUpInSets ----
\* x \in {"a", "b"}, x \in DOMAIN f, x = <<>> and @, for names, fields and elements, true and false, as a value and as a condition; an argument that is only asked for later, twice; and names that hide another one.
EXTENDS Integers, Sequences
CONSTANTS M, O
VARIABLES n, r, out
R0 == [a |-> "x", b |-> <<>>, c |-> [p |-> 1, q |-> <<"x", "z">>], i |-> 1, f |-> [k \in 0..2 |-> k * k], g |-> [k \in {"x", "y"} |-> k]]
Init == n = 0 /\ out = <<>> /\ r = R0
In(q, x, i) == <<q.a \in {"x", "y"}, q.a \notin {"x", "y"}, x \in {"z", "y", M}, x \in {M, O}, q.c.q[1] \in {"x"}, q.a \in {}, x \in DOMAIN q, x \notin DOMAIN q, x \in DOMAIN q.c, i \in DOMAIN q.c.q, i \notin DOMAIN q.c.q, i \in DOMAIN q.f, x \in DOMAIN q.g, i + 1 \in DOMAIN q.c.q, i \in DOMAIN q.b, x \in {"x", "x"}>>
Empty(q, i) == <<q.b = <<>>, q.b # <<>>, q.c.q = <<>>, q.c.q # <<>>, IF q.b = <<>> THEN "none" ELSE "some", q.b = <<>> /\ q.c.q # <<>>, ~(q.b = <<>>), [k \in {} |-> k] = <<>>, q.f # <<>>>>
At(q, i) == <<[q EXCEPT !.c.p = @ + 1, !.i = @ * 2 + @].c, [q EXCEPT !.c = IF @.p = 1 THEN @.q ELSE @].c, [q EXCEPT !.b = IF @ = <<>> THEN <<@, @>> ELSE Append(@, 1)].b, [q EXCEPT !.a = IF @ \in {"x", "z"} THEN @ ELSE "no"].a, [q EXCEPT !.f = [@ EXCEPT ![1] = @ + 5]].f, [q EXCEPT !.c.q[1] = <<@>>].c.q, [q EXCEPT !.c = [k \in DOMAIN @ |-> @[k]]].c>>
\* An @ in an @ of the same kind: the inner one counts.
Inner(q, i) == LET t == <<<<>>, <<i, <<>>>>, <<q.a, <<"z", "y">>>>>> IN
  <<[t EXCEPT ![2] = [@ EXCEPT ![2] = IF @ = <<>> THEN "empty" ELSE "full"]], [t EXCEPT ![3] = [@ EXCEPT ![1] = @ \in {"x"}, ![2] = [@ EXCEPT ![1] = @ \in {"z"}]]],
    [[a |-> [a |-> [a |-> i, b |-> "x"], b |-> "y"], b |-> "z"] EXCEPT !.a = [@ EXCEPT !.a = [@ EXCEPT !.b = @ \in {"x"}, !.a = @ = i], !.b = @ \in {"y"}], !.b = @ \in {"z"}],
    [t EXCEPT ![2] = [@ EXCEPT ![2] = i \in DOMAIN @]], [t EXCEPT ![3] = <<@ = <<>>, [@ EXCEPT ![2] = @ # <<>>], [@ EXCEPT ![2] = Len(@)], 3 \in DOMAIN @>>]>>
Late(x, y) == IF y = 0 THEN <<>> ELSE IF x = <<>> THEN <<x, x>> ELSE <<x[1], x = <<>>, Len(x), x[1] \in {"x", "y"}>>
Hides(x) == LET k == x IN LET s == [y \in 1..2 |-> IF y = k THEN k ELSE x + y] IN <<s, k, [s EXCEPT ![k] = @ + k]>>
Next == n < 12 /\ n' = n + 1 /\ out' = <<Inner(r, r.i), In(r, r.a, r.i), In(r, "q", 0), Empty(r, r.i), At(r, r.i), Late(SubSeq(r.c.q, 1, n % 3), n % 4), Hides(r.i)>>
        /\ r' = [r EXCEPT !.a = CASE n % 4 = 0 -> "y" [] n % 4 = 1 -> "a" [] n % 4 = 2 -> "z" [] OTHER -> "x", !.b = IF n % 2 = 0 THEN <<n>> ELSE <<>>, !.i = (n % 2) + 1, !.c.q = IF n % 3 = 0 THEN <<"y">> ELSE <<"x", "z">>]
====
