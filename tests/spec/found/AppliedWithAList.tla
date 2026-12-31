---- MODULE AppliedWithAList ----
\* f[x] and x \in DOMAIN f for functions whose arguments stand in a list: numbers with gaps, strings, one, many, and what an EXCEPT, :> and @@ make; also when the list isn't sorted yet.
EXTENDS Integers, Sequences, TLC
CONSTANT M
VARIABLES n, f, g, out
F(i) == [k \in {i, i + 2, i + 7, 40} |-> <<k, i>>]
G(i) == [k \in {"b", "a", "x" \o ToString(i)} |-> IF k = "a" THEN i ELSE 0]
L(i) == [k \in {2 * j : j \in 0..19} |-> k + i]
O(i) == (i :> "one") @@ ((i + 5) :> "two") @@ (3 :> "three")
In(h, x, i) == <<h.f[i], h.f[i + 2], h.f[x], h.f[40][1], h.g["a"], h.g[h.k], h.o[i + 5], h.l[2 * i], h.f[i][2] + 1, i + 1 \in DOMAIN h.f, i \in DOMAIN h.f, h.k \in DOMAIN h.g, "zz" \in DOMAIN h.g, 3 \in DOMAIN h.o, 7 \notin DOMAIN h.l, IF i + 7 \in DOMAIN h.f /\ h.k \in DOMAIN h.g THEN h.f[i + 7] ELSE <<>>>>
Change(h, i) == [h EXCEPT !.f = [@ EXCEPT ![i] = <<0, 0>>, ![40][2] = @ + 1], !.g["b"] = @ + 1, !.o = (100 :> "new") @@ @]
Init == n = 0 /\ out = <<>> /\ f = F(0) /\ g = G(0)
Next == n < 9 /\ n' = n + 1 /\ f' = [F(n + 1) EXCEPT ![40] = f[40]] /\ g' = G(n + 1)
        /\ LET h == [f |-> f, g |-> g, l |-> L(n), o |-> O(n), k |-> IF n % 2 = 0 THEN "b" ELSE "a"] IN out' = <<In(h, n + 7, n), In(Change(h, n), n, n), Change(h, n), {f[k][1] : k \in DOMAIN f}, [k \in DOMAIN g |-> g[k]]>>
====
