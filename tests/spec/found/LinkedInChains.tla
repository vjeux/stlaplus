---- MODULE LinkedInChains ----
\* P /\ Q, P \/ Q, P => Q, ~P and lists of these, in each other, where every part only has to be looked up: all ways through them, as a condition, as a value, and as a part of something else. With 1 where a part must not be asked for.
EXTENDS Integers, Sequences
CONSTANTS M, O
VARIABLES n, out
B(i, k) == (i \div (2 ^ k)) % 2 = 1
R(i) == [a |-> B(i, 0), b |-> B(i, 1), c |-> B(i, 2), d |-> B(i, 3), s |-> IF B(i, 0) THEN <<>> ELSE <<i>>, k |-> IF B(i, 1) THEN "x" ELSE "y", m |-> IF B(i, 2) THEN M ELSE O, f |-> [j \in 1..(i % 4) |-> j], g |-> [j \in 0..2 |-> i]]
Ways(r, q, i) == <<
  IF r.a \/ r.b THEN 1 ELSE 0, IF r.a /\ r.b THEN 1 ELSE 0, IF r.a => r.b THEN 1 ELSE 0, IF ~r.a THEN 1 ELSE 0, IF ~(r.a \/ r.b) THEN 1 ELSE 0, IF ~(r.a /\ ~r.b) THEN 1 ELSE 0,
  IF (r.a \/ r.b) /\ (r.c \/ r.d) THEN 1 ELSE 0, IF (r.a /\ r.b) \/ (r.c /\ r.d) THEN 1 ELSE 0, IF (r.a => r.b) => (r.c => r.d) THEN 1 ELSE 0, IF ~((r.a => ~r.b) /\ ~(r.c \/ ~r.d)) THEN 1 ELSE 0,
  IF /\ r.a \/ r.b
     /\ \/ r.c
        \/ (~r.d /\ r.a)
     /\ ~(r.b /\ r.c) THEN 1 ELSE 0,
  r.a \/ r.b, (r.a /\ r.b) \/ ~r.c, r.a => (r.b \/ r.c), ~r.a /\ ~r.b, [z |-> r.a /\ (r.b => r.c)].z,
  r.k = "x" /\ r.s # <<>>, r.k # "x" \/ r.s = <<>>, r.m = M \/ r.k \in {"y", "z"}, r.m # M /\ r.m \in {O}, i \in {M, O} \/ r.f = <<>>, r.f # <<>> => 1 \in DOMAIN r.f, i % 5 \in DOMAIN r.g /\ i % 4 \in DOMAIN r.f,
  r.s = q.s /\ r.k = q.k, r.s # q.s \/ r.g = q.g, r.f = q.f => r.g # q.g, Len(r.f) = 2 \/ Len(r.s) = 1, Len(r.f) < Len(r.s) \/ i > 9,
  r \in {M, O} \/ i = 3, r \notin {M, O} /\ i # 3, r.f \in {M} \/ r.s \in {O, M}, i \in DOMAIN r.g, i \in DOMAIN r.f \/ i = 9, i \notin DOMAIN r.g /\ r.k \in DOMAIN r, Len(r.f) + 1 = 3 \/ Len(r.f) = i>>
\* What stands behind a part that decides is never asked for: 1 is no truth value.
Never(r) == <<IF r.a \/ TRUE \/ 1 THEN 1 ELSE 0, IF FALSE /\ 1 THEN 1 ELSE 0, IF FALSE => 1 THEN 1 ELSE 0, IF (r.a /\ ~r.a) /\ 1 THEN 1 ELSE 0, IF ~(r.a \/ ~r.a) => 1 THEN 1 ELSE 0, (r.a \/ ~r.a) \/ (r.z = 1), (r.a /\ ~r.a) /\ (r.s[7] = 1),
  CASE r.a -> 1 [] r.a \/ r.b -> 2 [] ~r.a /\ ~r.b /\ r.c -> 3 [] ~(r.a \/ r.b \/ r.c) -> 4 [] 1 -> 5, CASE r.a /\ r.b -> 1 [] r.c /\ r.d -> 2 [] OTHER -> 3>>
Late(x, y) == IF (x.a \/ y.b) /\ y.a THEN x.k ELSE IF x.b => y.k = "x" THEN y.k ELSE "none"
Init == n = 0 /\ out = <<>>
Next == n < 16 /\ n' = n + 1 /\ out' = <<Ways(R(n), R((n * 7) % 16), n), Never(R(n)), Late(R(n), R((n * 3) % 16)), LET r == R(n) IN \E i \in 1..3 : (r.a /\ i = 2) \/ (r.b /\ i = 3), {i \in 0..15 : R(i).a /\ (R(i).b \/ i > n)}>>
====
