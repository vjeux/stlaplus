---- MODULE RowInItsOrder ----
\* TLC's function from @@ has its arguments in the order in which they were written until somebody sorts it. ToString shows this order, of the function itself, in a set or a record, behind an EXCEPT and behind another @@. Whoever asks for the domain sorts it first, so CHOOSE takes the first one of the sorted ones, and a name of a LET whose function has been compared shows it sorted, too. The last step prints the message of an Assert.
EXTENDS Integers, TLC
VARIABLE x
Word(n) == "z" :> n @@ "b" :> 1 @@ "y" :> 2 @@ "a" :> 3 @@ "x" :> 4 @@ "b" :> 5 @@ "c" :> 6 @@ "w" :> 7 @@ "d" :> 8 @@ "zz" :> 9
Pair(n) == <<2, 1>> :> n @@ <<1, 2>> :> 1 @@ <<2, 0>> :> 2 @@ <<0, 3>> :> 3 @@ <<1, 1>> :> 4 @@ <<1, 2>> :> 5 @@ <<0, 1>> :> 6 @@ <<2, 2>> :> 7 @@ <<0, 0>> :> 8
Init == x = 0
Next == /\ x < 3
        /\ x' = x + 1
        /\ PrintT(ToString(Word(x))) /\ PrintT(ToString(Pair(x)))
        /\ PrintT(ToString([Word(x) EXCEPT !["a"] = 0])) /\ PrintT(ToString([Pair(x) EXCEPT ![<<1, 1>>] = 0]))
        /\ PrintT(ToString(Word(x) @@ "aa" :> 0)) /\ PrintT(ToString("aa" :> 0 @@ Word(x))) /\ PrintT(ToString(Pair(x) @@ <<0, 2>> :> 0))
        /\ PrintT(ToString({Word(x)})) /\ PrintT(ToString([a |-> Pair(x)]))
        /\ PrintT(ToString(DOMAIN Word(x))) /\ PrintT(CHOOSE k \in DOMAIN Pair(x) : TRUE) /\ PrintT(CHOOSE k \in DOMAIN Word(x) : k # "x")
        /\ LET w == Word(x) IN w = w /\ PrintT(ToString(w)) /\ PrintT(w)
        /\ Assert(x < 2, Word(x))
====
