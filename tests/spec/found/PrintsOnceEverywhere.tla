---- MODULE PrintsOnceEverywhere ----
\* Every part of every kind of expression prints when somebody works it out. So it is seen how often TLC does that, and in which order. All of it stands in definitions that are called.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLE n
S(k, x) == IF PrintT(k) THEN x ELSE x
R(k, x) == IF PrintT(k) THEN [a |-> x, b |-> "s", c |-> <<>>, d |-> {}, e |-> {x}, f |-> <<x, 7>>] ELSE [a |-> 0]
Ranges(x) == <<R("r1", x).a \in 0..2, R("r2", x).a \notin 1..2, S("r3", x) \in S("r4", 0)..S("r5", 2), R("r6", x).a \in S("r7", 0)..S("r8", x), S("r9", x) \notin 1..3, R("ra", x).f[1] \in 0..9, R("rb", x)["a"] \in 0..1>>
Equals(x) == <<R("e1", x).a = 1, 1 = R("e2", x).a, R("e3", x).a # x, S("e4", x) = S("e5", 1), R("e6", x).b = "s", R("e7", x).b # "t", R("e8", x).c = <<>>, R("e9", x).c # <<>>, R("ea", x).d = {}, R("eb", x).d # {}, R("ec", x).e = {x}, S("ed", <<x>>) = <<1>>, R("ee", x) = R("ef", 1)>>
Members(x) == <<R("m1", x).a \in {1, 2}, R("m2", x).a \notin {1, 2}, S("m3", x) \in {0, 3}, R("m4", x).b \in DOMAIN R("m5", x), R("m6", x).a \in DOMAIN R("m7", x).f, S("m8", x) \in S("m9", {1}), R("ma", x).a \in R("mb", x).e, R("mc", x).b \in {"s", "t"}, S("md", x) \in {S("me", 1), S("mf", 2)}>>
Numbers(x) == <<S("n1", x) + S("n2", 1), R("n3", x).a - 1, S("n4", x) * S("n5", 2), S("n6", 7) \div S("n7", 2), S("n8", x) % 2, -S("n9", x), S("na", x) < S("nb", 1), R("nc", x).a > 1, S("nd", x) <= 1, 1 >= S("ne", x), Len(S("nf", <<x>>)), Cardinality(S("ng", {x})), R("nh", x).a + R("ni", x).a, S("nj", x) .. S("nk", 2)>>
Lists(x) == <<Head(S("l1", <<x>>)), Tail(S("l2", <<x>>)), Append(S("l3", <<x>>), S("l4", x)), S("l5", <<x>>) \o S("l6", <<1>>), SubSeq(S("l7", <<x, x>>), S("l8", 1), S("l9", 1)), S("la", <<x, 5>>)[S("lb", 2)], R("lc", x).f[S("ld", 1)], S("le", <<<<x>>>>)[1][S("lf", 1)], [S("lg", <<x, 5>>) EXCEPT ![S("lh", 1)] = S("li", @ + 1)], [R("lj", x) EXCEPT !.a = S("lk", @), !.b = S("ll", 3)].a>>
Sets(x) == <<S("s1", {x}) \cup S("s2", {1}), S("s3", {x}) \cap S("s4", {1}), S("s5", {x}) \ S("s6", {1}), S("s7", {x}) \subseteq S("s8", {1, 2}), UNION S("s9", {{x}}), Cardinality(SUBSET S("sa", {x})), DOMAIN R("sb", x).f, {S("sc", y) : y \in S("sd", {x, 9})}, {y \in S("se", {x, 9}) : S("sf", y) > 5}, S("sg", <<x, 1>>) \in S("sh", {x}) \X S("si", {1})>>
Ways(x) == <<IF S("w1", x) = 1 THEN S("w2", 1) ELSE S("w3", 2), CASE R("w4", x).a = 1 -> S("w5", 1) [] R("w6", x).a \in 2..3 -> S("w7", 2) [] OTHER -> S("w8", 3), LET y == S("w9", x) IN y + y, S("wa", x) > 1 /\ S("wb", x) > 0, S("wc", x) > 1 \/ S("wd", x) > 0, S("we", x) > 1 => S("wf", x) > 2, (S("wg", x) > 1) <=> (S("wh", x) > 0), ~(S("wi", x) > 1), (S("wj", x) > 1) = (S("wk", x) > 0)>>
Many(x) == <<\E y \in S("q1", 0..2) : S("q2", y) = x, \A y \in S("q3", 0..2) : S("q4", y) < x, CHOOSE y \in S("q5", 0..3) : S("q6", y) >= x, [y \in S("q7", {1, 2}) |-> S("q8", y + x)][2], [a |-> S("q9", x), b |-> S("qa", 1)].a, <<S("qb", x), S("qc", 1)>>[1], \E y \in 0..1, z \in S("qd", {x}) : R("qe", z).a \in y..1>>
Init == n = 0
Next == n < 3 /\ n' = n + 1
Inv == PrintT(<<Ranges(n), Equals(n), Members(n), Numbers(n), Lists(n), Sets(n), Ways(n), Many(n)>>)
====
