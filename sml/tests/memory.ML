(*  Title:      tests/memory.ML

Objects of every kind and size, reached in every way that there is, while others move: from values at the top level, from functions that
wait for an answer, from arguments that were evaluated already, from old arrays and references that got something new, from closures,
from exceptions on their way, from threads that wait for a mutex, a condition, a time or their start, from their local values, and from
streams. Each line has a sum of all that was found again.

Run the program with SML_STRESS=1, 2, 3 .. to collect at every place where that can happen.
*)

structure Main =
struct

fun line name n = TextIO.print (name ^ ": " ^ Int.toString n ^ "\n");
val prime = 1000003;
fun add (a, b) = (a * 31 + b) mod prime;


(* things *)

datatype thing =
    Nothing
  | Number of int
  | Node of thing * int * thing
  | Row of thing list
  | Function of int -> int
  | Text of string
  | Fields of {a: thing, b: int * int, c: string}
  | Real of real
  | Cell of thing Unsynchronized.ref
  | Vec of thing vector
  | Bytes of Word8Vector.vector;

(*The sum of all that is in a thing, not deeper than d.*)
fun sum _ Nothing = 1
  | sum _ (Number n) = add (2, n mod prime)
  | sum 0 _ = 3
  | sum d (Node (l, n, r)) = add (add (sum (d - 1) l, n), sum (d - 1) r)
  | sum d (Row ts) = fold (fn t => fn s => add (s, sum (d - 1) t)) ts 4
  | sum _ (Function f) = add (5, f 7)
  | sum _ (Text s) = fold_index_chars s
  | sum d (Fields {a, b = (m, n), c}) = add (add (sum (d - 1) a, m), add (n, fold_index_chars c))
  | sum _ (Real x) = add (6, Real.round (x * 8.0) mod prime)
  | sum d (Cell r) = add (7, sum (d - 1) (! r))
  | sum d (Vec v) = Vector.foldl (fn (t, s) => add (s, sum (d - 1) t)) 8 v
  | sum _ (Bytes v) = Word8Vector.foldl (fn (w, s) => add (s, Word8.toInt w)) 9 v
and fold_index_chars s = CharVector.foldl (fn (c, n) => add (n, Char.ord c)) 10 s;

val total = sum 12;

(*A thing that depends on n only, with about 2^d parts.*)
fun make d n =
  if d = 0 then (if n mod 3 = 0 then Nothing else Number n)
  else
    (case n mod 11 of
      0 => Node (make (d - 1) (n + 1), n, make (d - 1) (n + 2))
    | 1 => Row [make (d - 1) (n + 3), make (d - 1) (n + 4)]
    | 2 => let val t = make (d - 1) (n + 5) in Function (fn i => add (i + n, sum 3 t)) end
    | 3 => Node (Text ("text " ^ Int.toString n), n, make (d - 1) (n + 1))
    | 4 => Fields {a = make (d - 1) (n + 7), b = (n, n + 1), c = Int.toString (n * n)}
    | 5 => Node (Real (Real.fromInt n / 8.0), n, make (d - 1) (n + 2))
    | 6 => Cell (Unsynchronized.ref (make (d - 1) (n + 8)))
    | 7 => Vec (Vector.tabulate (3, fn i => make (d - 1) (n + i)))
    | 8 => Node (Number (IntInf.pow (n + 2, 40)), n, make (d - 1) (n + 1))
    | 9 => Row (map (fn i => Number (n * i)) (1 upto 5) @ [make (d - 1) (n + 1)])
    | _ => Node (make (d - 1) (n + 9), n, Bytes (Word8Vector.tabulate (n mod 50, fn i => Word8.fromInt (i + n)))));

(*Makes things that nobody needs and collects everything.*)
val collections = Unsynchronized.ref 0;
fun churn () =
 (ignore (List.tabulate (20, fn i => total (make 2 i)));
  collections := ! collections + 1;
  if ! collections mod 7 = 0 then ML_Heap.full_gc () else ());
fun churned x = (churn (); x);


(* values at the top level *)

val top_thing = make 6 11;
val top_pair = (make 3 5, make 3 6);
val top_cell = Unsynchronized.ref (make 4 2);
val top_array = Array.tabulate (40, fn i => make 2 i);
val top_large = Array.array (5000, Nothing);
val top_function = let val t = make 3 13 in fn x => add (x, total t) end;
val top_list = Unsynchronized.ref ([]: thing list);

fun top () =
 (churn ();
  line "top, made at the start" (add (total top_thing, add (total (#1 top_pair), total (#2 top_pair))));
  line "top, function" (top_function 5);
  List.app (fn n => (top_cell := make 4 n; churn (); Array.update (top_array, n, make 3 n); churn (); Array.update (top_large, n * 100, make 3 n);
    top_list := make 2 n :: ! top_list; churn ())) (1 upto 30);
  line "top, cell" (total (! top_cell));
  line "top, array" (Array.foldl (fn (t, s) => add (s, total t)) 0 top_array);
  line "top, large array" (Array.foldl (fn (t, s) => add (s, total t)) 0 top_large);
  line "top, list" (fold (fn t => fn s => add (s, total t)) (! top_list) 0));


(* functions that wait for an answer *)

fun deep n =
  if n = 0 then churned 1
  else
    let
      val x = make (n mod 4) n;
      val (y, z) = (Number n, [x, x]);
      val s = deep (n - 1);
    in add (add (s, total x), add (total y, total (Row z))) end;

fun not_deep n s = if n = 0 then s else let val t = make 3 n in not_deep (n - 1) (add (churned s, total t)) end;

(*Many values at once.*)
fun wide n =
  let
    val a = make 2 n; val b = make 2 (n + 1); val c = make 2 (n + 2); val d = make 2 (n + 3); val e = make 2 (n + 4);
    val f = make 2 (n + 5); val g = make 2 (n + 6); val h = make 2 (n + 7); val i = make 2 (n + 8); val j = make 2 (n + 9);
    val k = make 2 (n + 10); val l = make 2 (n + 11); val m = make 2 (n + 12); val o' = make 2 (n + 13); val p = make 2 (n + 14);
    val q = make 2 (n + 15); val r = make 2 (n + 16); val s = make 2 (n + 17); val t = make 2 (n + 18); val u = make 2 (n + 19);
    val v = make 2 (n + 20); val w = make 2 (n + 21); val x = make 2 (n + 22); val y = make 2 (n + 23); val z = make 2 (n + 24);
    val _ = churn ();
    val one = total (Row [a, b, c, d, e, f, g, h, i, j, k, l, m]);
    val _ = churn ();
  in add (one, total (Row [o', p, q, r, s, t, u, v, w, x, y, z, a])) end;

(*Arguments that were evaluated before one that collects: of every kind, a value at the top level among them.*)
fun five a b c d e = add (total a, add (total b, add (total c, add (total d, total e))));
fun tuple (a, b, c, d) = add (total a, add (total b, add (total c, total d)));
fun arguments n =
  let val p = (make 2 n, make 2 (n + 1)); val r = Unsynchronized.ref (make 2 (n + 2)) in
    add (five top_thing (#2 p) (! r) (make 2 (n + 3)) (churned (make 2 (n + 4))),
      add (tuple (#1 top_pair, ! top_cell, #1 p, (r := make 3 n; churned (! r))),
        add (five (churned (#1 p)) (churned (! r)) top_thing (churned (#2 p)) (churned (hd (! top_list))),
          total (Fields {a = ! top_cell, b = (n, churned n), c = churned "c" ^ Int.toString n}))))
  end;

fun waiting () =
 (line "deep" (deep 400);
  line "deep, 20000 calls" (let fun go n = if n = 0 then churned 0 else let val t = Number n in add (go (n - 1), total t) end in go 20000 end);
  line "not deep" (not_deep 60 0);
  line "wide" (fold (fn n => fn s => add (s, wide n)) (1 upto 12) 0);
  line "arguments" (fold (fn n => fn s => add (s, arguments n)) (1 upto 30) 0));


(* closures *)

fun curried a b c d = add (total a, add (total b, add (total c, total d)));
fun closures n =
  let
    val a = make 3 n; val b = make 3 (n + 1);
    val f1 = curried a; val _ = churn ();
    val f2 = f1 b; val _ = churn ();
    val f3 = f2 (make 3 (n + 2)); val _ = churn ();
    val both = (fn x => add (x, total a)) o (fn x => add (churned x, total b));
    val chain = fold (fn i => fn f => let val t = make 1 (n + i) in fn x => add (f (churned x), total t) end) (1 upto 6) (fn x => x);
    val several = map (fn i => let val t = make 2 i in (fn () => total t, fn x => f2 t x) end) (1 upto 5);
    val _ = churn ();
  in fold (fn (f, g) => fn s => add (add (s, f ()), g (Number n))) several (add (f3 a, add (both 3, chain 4))) end;


(* arrays and vectors of all sizes, with a header: around a line, the largest object that moves, a large object, a block *)

val sizes = [0, 1, 2, 3, 15, 30, 31, 32, 33, 62, 63, 64, 1000, 1022, 1023, 1024, 1025, 4094, 4095, 4096, 4097, 8190, 8191, 8192, 8193, 20000];

fun arrays () =
  let
    val old = map (fn n => (n, Array.array (n, Nothing))) sizes;
    val _ = churn ();
    fun fill k = List.app (fn (n, a) => if n = 0 then () else (Array.update (a, k * 7919 mod n, make 2 k); Array.update (a, n - 1, make 2 (k + 1)))) old;
    val _ = List.app (fn k => (fill k; churn ())) (1 upto 14);
    val vectors = map (fn n => Vector.tabulate (n, fn i => if i mod 97 = 0 orelse i = n - 1 then make 2 i else Nothing)) sizes;
    val _ = churn ();
    val slices = map (fn v => Vector.map (fn t => t) v) vectors;
    val _ = churn ();
    fun sum_vector v = Vector.foldl (fn (t, s) => add (s, total t)) (Vector.length v) v;
  in
    List.app (fn (n, a) => line ("array of " ^ Int.toString n) (Array.foldl (fn (t, s) => add (s, total t)) 0 a)) old;
    List.app (fn v => line ("vector of " ^ Int.toString (Vector.length v)) (sum_vector v)) vectors;
    line "copies" (fold (fn v => fn s => add (s, sum_vector v)) slices 0);
    line "equal" (length (filter (fn (v, w) => Vector.length v = Vector.length w andalso sum_vector v = sum_vector w) (vectors ~~ slices)))
  end;

fun texts () =
  let
    val lengths = [0, 1, 3, 4, 5, 100, 119, 120, 121, 4000, 4087, 4088, 4089, 4096, 16375, 16376, 16377, 16384, 40000];
    val ss = map (fn n => CharVector.tabulate (n, fn i => Char.chr (32 + (i * 7 + n) mod 90))) lengths;
    val bs = map (fn n => Word8Array.tabulate (n, fn i => Word8.fromInt (i + n))) lengths;
    val _ = churn ();
    val _ = List.app (fn b => if Word8Array.length b = 0 then () else Word8Array.update (b, Word8Array.length b - 1, 0w99)) bs;
    val numbers = map (fn n => IntInf.pow (3, n)) [1, 20, 100, 1000, 5000, 40000];
    val _ = churn ();
    val twice = map (fn s => s ^ s) ss; val _ = churn ();
    val more = map (fn n => (n + 1) * (n - 1) div (n + 2)) numbers; val _ = churn ();
  in
    line "strings" (fold (fn s => fn n => add (n, fold_index_chars s)) (ss @ twice) 0);
    line "bytes" (fold (fn b => fn n => Word8Array.foldl (fn (w, s) => add (s, Word8.toInt w)) n b) bs 0);
    line "numbers" (fold (fn i => fn n => add (n, i mod prime)) (numbers @ more) 0)
  end;


(* references: identity, and ways back to where they came from *)

datatype ring = Ring of int * ring option Unsynchronized.ref;
fun references () =
  let
    val cells = map (fn n => Ring (n, Unsynchronized.ref NONE)) (1 upto 50);
    val _ = churn ();
    fun link (Ring (_, r) :: (rest as c :: _)) = (r := SOME c; link rest) | link [Ring (_, r)] = r := SOME (hd cells) | link [] = ();
    val _ = link cells; val _ = churn ();
    fun walk 0 _ s = s | walk k (Ring (n, r)) s = walk (k - 1) (the (! r)) (add (s, n));
    val rs = map (fn n => Unsynchronized.ref n) (1 upto 40); val _ = churn (); val rs' = rev (rev rs); val _ = churn ();
    val pairs = map (fn r => (r, r)) rs; val _ = churn ();
    val t = make 5 3; val u = (t, [t, t]); val _ = churn ();
  in
    line "ring" (walk 1000 (hd cells) 0);
    line "the same cells" (length (filter (op =) (rs ~~ rs')));
    line "other cells" (length (filter (op =) (rs ~~ (tl rs @ [hd rs]))));
    line "pairs of one cell" (length (filter (fn (a, b) => (a := ! a + 1; ! b = ! a)) pairs));
    line "one object" (length (filter (fn x => pointer_eq (x, #1 u)) (#2 u)));
    line "place of a cell" (find_index (fn r => r = nth rs' 17) rs)
  end;


(* exceptions on their way *)

exception Way of thing * (int -> int) * thing list;
fun thrower n =
  if n = 0 then raise Way (make 3 1, fn x => add (x, 1), [])
  else
    let val t = make 2 n in
      thrower (n - 1) handle Way (a, f, ts) => (churn (); raise Way (Node (a, n, t), (fn x => f (add (x, n))), t :: ts))
    end;
fun exceptions () =
 (line "exceptions" ((thrower 40; 0) handle Way (a, f, ts) => (churn (); add (sum 60 a, add (f 3, total (Row ts)))));
  line "failures" (fold (fn n => fn s => add (s, fold_index_chars
    ((churn (); if n mod 2 = 0 then error ("message " ^ Int.toString n) else raise Fail ("text " ^ Int.toString n)) handle ERROR m => churned m | Fail m => churned m)))
    (1 upto 20) 0);
  line "exception as a value" (let val e = Way (make 3 8, I, [make 2 9]); val _ = churn (); val r = Exn.capture (fn () => raise e) (); val _ = churn ()
    in (case r of Exn.Exn (Way (a, _, ts)) => add (total a, total (Row ts)) | _ => 0) end));


(* threads *)

val lock = Thread.Mutex.mutex ();
val changed = Thread.ConditionVar.conditionVar ();
fun locked f = (Thread.Mutex.lock lock; let val x = f () in Thread.Mutex.unlock lock; x end);
val tag = Universal.tag () : thing Universal.tag;

fun threads () =
  let
    val results = Array.array (32, 0);
    val finished = Unsynchronized.ref 0;
    val turn = Unsynchronized.ref 0;
    val gate = Thread.Mutex.mutex ();
    val _ = Thread.Mutex.lock gate;
    fun finish i s = locked (fn () => (Array.update (results, i, s); finished := ! finished + 1; Thread.ConditionVar.broadcast changed));
    (*waits for its turn, with things in its functions; the next one gets a thing from it*)
    val passed = Unsynchronized.ref (make 3 4);
    fun by_turns i () =
      let
        val mine = make 4 i; val more = [make 2 i, mine];
        val _ = Thread.Mutex.lock lock;
        val _ = while ! turn <> i do Thread.ConditionVar.wait (changed, lock);
        val got = total (! passed);
        val _ = passed := make 3 (i + 20); val _ = turn := i + 1; val _ = Thread.ConditionVar.broadcast changed; val _ = Thread.Mutex.unlock lock;
        val _ = churn ();
      in finish i (add (got, total (Row more))) end;
    (*waits for a mutex*)
    fun at_gate i () =
      let val mine = make 4 i; val _ = Thread.Mutex.lock gate; val s = total mine; val _ = Thread.Mutex.unlock gate in finish i (add (s, total (churned mine))) end;
    (*waits for some time in several ways*)
    fun sleeps i () =
      let
        val mine = make 4 i;
        val _ = OS.Process.sleep (Time.fromMilliseconds 30);
        val _ = OS.IO.poll ([], SOME (Time.fromMilliseconds 20));
        val _ = locked (fn () => Thread.ConditionVar.waitUntil (Thread.ConditionVar.conditionVar (), lock, Time.now () + Time.fromMilliseconds 20));
      in finish i (total mine) end;
    (*values of its own*)
    fun local_values i () =
      let
        val _ = Thread.Thread.setLocal (tag, make 4 i);
        val _ = churn (); val a = total (the (Thread.Thread.getLocal tag));
        val _ = Thread.Thread.setLocal (tag, make 3 (i + 1)); val _ = churn ();
      in finish i (add (a, total (the (Thread.Thread.getLocal tag)))) end;
    fun fork f = ignore (Thread.Thread.fork (f, [Thread.Thread.EnableBroadcastInterrupt true]));
    val _ = List.app (fn i => fork (by_turns i)) (rev (0 upto 7));
    val _ = List.app (fn i => fork (at_gate i)) (8 upto 13);
    val _ = List.app (fn i => fork (sleeps i)) (14 upto 19);
    val _ = List.app (fn i => fork (local_values i)) (20 upto 25);
    (*started while others collect: their functions are all that they have*)
    val _ = List.app (fn i => let val t = make 4 i in fork (fn () => finish i (total t)); churn () end) (26 upto 31);
    val _ = List.app (fn _ => churn ()) (1 upto 20);
    val _ = Thread.Mutex.unlock gate;
    val _ = Thread.Mutex.lock lock;
    val _ = while ! finished < 32 do Thread.ConditionVar.wait (changed, lock);
    val _ = Thread.Mutex.unlock lock;
  in Array.appi (fn (i, s) => line ("thread " ^ Int.toString i) s) results end;

fun tasks () =
  let
    val shared = Synchronized.var "shared" [make 3 1];
    val lazy_things = map (fn n => Lazy.lazy (fn () => churned (make 3 n))) (1 upto 10);
    val _ = churn ();
    val futures = map (fn n => Future.fork (fn () => (churn (); Synchronized.change shared (fn ts => ts); total (Lazy.force (nth lazy_things (n mod 10)))))) (1 upto 30);
    val _ = churn ();
    val s = fold (fn x => fn s => add (s, Future.join x)) futures 0;
    val _ = Synchronized.change shared (fn ts => make 3 2 :: ts); val _ = churn ();
  in
    line "futures" s;
    line "lists in parallel" (fold (fn n => fn s => add (s, n)) (Par_List.map (fn n => total (churned (make 3 n))) (1 upto 40)) 0);
    line "synchronized" (total (Row (Synchronized.value shared)))
  end;


(* streams, and printing by type *)

exception Shown of (int * string option * int list * {a: char, b: bool}) list;
fun streams () =
  let
    val name = "memory.tmp";
    val out = TextIO.openOut name; val _ = churn ();
    val _ = List.app (fn n => (TextIO.output (out, "line " ^ Int.toString n ^ "\n"); if n mod 100 = 0 then churn () else ())) (1 upto 1000);
    val _ = TextIO.closeOut out;
    val inp = TextIO.openIn name; val _ = churn ();
    fun read s = (case TextIO.inputLine inp of NONE => s | SOME l => read (add (s, fold_index_chars (if String.size l mod 50 = 0 then churned l else l))));
    val s = read 0;
    val _ = TextIO.closeIn inp; val _ = OS.FileSys.remove name;
  in
    line "lines of a file" s;
    line "printed" (fold_index_chars (General.exnMessage (Shown (map (fn n => (n, SOME (Int.toString n), [n, n + 1], {a = #"c", b = n mod 2 = 0})) (1 upto 60)))))
  end;

fun run () =
 (top (); waiting (); line "closures" (fold (fn n => fn s => add (s, closures n)) (1 upto 25) 0); arrays (); texts (); references ();
  exceptions (); threads (); tasks (); streams (); top ();
  OS.Process.exit OS.Process.success);

end;
