(*  Title:      dump.ML

Reads the typed syntax trees that the patched Poly/ML writes (see polyml/).
*)

structure Dump =
struct

(* types, with abbreviations expanded *)

datatype ty =
  TVar of int * bool                      (*number, equality*)
| TCon of string * string * ty list       (*name, unique description, arguments*)
| TFun of ty * ty
| TRec of (string * ty) list              (*sorted by label*)
| TOver of string list                    (*overloaded and never resolved: the types that it could have*)
| TBad;

type loc = {file: string, l1: int, p1: int, l2: int, p2: int};

datatype class = CVal | CPat | CExn of int | CCon of int * int;  (*fields as written, constructors of the type*)

type value = {name: string, class: class, access: string, decl: (string * int * int) option, uid: int};

datatype iface = Iface of {vals: (string * value * ty) list, strs: (string * iface) list};

datatype exp =
  Id of loc * string * ty * value
| Lit of loc * string * string * ty
| App of loc * bool * ty * exp * exp
| If of loc * exp * exp * exp
| Tup of loc * ty * exp list
| Con of loc * exp
| As of loc * exp * exp
| Fn of loc * ty * (loc * exp * exp) list
| Let of loc * dec list * exp list
| Seq of loc * exp list
| Raise of loc * exp
| Handle of loc * exp * (loc * exp * exp) list
| While of loc * exp * exp
| Case of loc * ty * exp * (loc * exp * exp) list
| And of loc * exp * exp
| Or of loc * exp * exp
| Rec of loc * bool * ty * (string * exp) list
| Sel of loc * string * ty * ty
| List of loc * ty * exp list
| Wild of loc
| Unit of loc
| Par of loc * exp
| Empty
and dec =
  Val of loc * (loc * bool * exp * exp) list
| Fun of loc * fbind list
| Open of loc * string list * value list * string list
| Local of loc * dec list * dec list
| Type of loc
| Datatype of loc * (string * (value * ty) list) list
| Abstype of loc * (string * (value * ty) list) list * dec list
| Repl of loc * string * string
| Fix of loc
| Exn of loc * (loc * string * value * ty * exp option) list
| Do of exp
withtype fbind =
  {loc: loc, arity: int, value: value, ty: ty, res: ty,
    clauses: {loc: loc, name: string, args: exp list, body: exp} list};

datatype strdec =
  Structure of loc * {loc: loc, name: string, iface: iface, str: strexp} list
| Core of dec
| SLocal of loc * strdec list * strdec list
and strexp =
  Sid of loc * string
| Struct of loc * strdec list
| Fapp of loc * string * iface * iface * strexp
| Scon of loc * bool * strexp;

datatype topdec =
  Str of strdec
| Functor of loc * {loc: loc, name: string, arg: string, arg_iface: iface, res_iface: iface, body: strexp} list
| Signature of loc * (loc * string * iface) list;

datatype item =
  Program of loc * topdec list
| Text of string;


(* locations *)

fun loc_of e =
  (case e of
    Id (l, _, _, _) => l | Lit (l, _, _, _) => l | App (l, _, _, _, _) => l | If (l, _, _, _) => l
  | Tup (l, _, _) => l | Con (l, _) => l | As (l, _, _) => l | Fn (l, _, _) => l | Let (l, _, _) => l
  | Seq (l, _) => l | Raise (l, _) => l | Handle (l, _, _) => l | While (l, _, _) => l | Case (l, _, _, _) => l
  | And (l, _, _) => l | Or (l, _, _) => l | Rec (l, _, _, _) => l | Sel (l, _, _, _) => l | List (l, _, _) => l
  | Wild l => l | Unit l => l | Par (l, _) => l | Empty => {file = "", l1 = 0, p1 = 0, l2 = 0, p2 = 0});


(* generic trees *)

(*The type that Standard ML takes if nothing says which one it is.*)
fun default_type names =
  (case List.find (fn d => List.exists (fn n => n = d) names) ["IntInf.int", "real", "word", "char", "string"] of
    SOME d => d
  | NONE => "IntInf.int");

datatype tree = T of string * tree list | N of int | S of string | R of string;

exception Bad of string;

(*Isabelle puts the values of antiquotations into structures whose numbers differ from run to run: count them instead.*)
val structures = Unsynchronized.ref (Symtab.empty: int Symtab.table);

fun rename s =
  if String.isPrefix "Isabelle" s then
    let
      val (digits, rest) = Substring.splitl Char.isDigit (Substring.extract (s, 8, NONE));
      val number = Substring.string digits;
    in
      if number = "" orelse not (Substring.isEmpty rest orelse Substring.sub (rest, 0) = #".") then s
      else
        let
          val n =
            (case Symtab.lookup (! structures) number of
              SOME n => n
            | NONE => let val n = Symtab.size (! structures) + 1 in structures := Symtab.update (number, n) (! structures); n end);
        in "Isabelle" ^ Int.toString n ^ Substring.string rest end
    end
  else s;

local

fun is_space c = c = #" " orelse c = #"\n" orelse c = #"\r" orelse c = #"\t";
fun is_digit c = #"0" <= c andalso c <= #"9";

in

(*One tree from position i, with the position behind it.*)
fun parse_tree s =
  let
    val n = String.size s;
    fun get i = if i < n then String.sub (s, i) else #"\000";
    fun skip i = if i < n andalso is_space (get i) then skip (i + 1) else i;
    fun word i = if i < n andalso not (is_space (get i)) andalso get i <> #"(" andalso get i <> #")" then word (i + 1) else i;
    fun quoted i = if get i = #"\\" then quoted (i + 2) else if get i = #"\"" then i else if i >= n then raise Bad "string" else quoted (i + 1);
    fun tree i =
      let val i = skip i in
        if get i = #"(" then
          let
            val j = word (i + 1);
            val (ts, k) = trees (skip j) [];
          in (T (String.substring (s, i + 1, j - i - 1), ts), k + 1) end
        else if get i = #"\"" then
          let
            val j = quoted (i + 1);
            val raw = String.substring (s, i + 1, j - i - 1);
            val str = if CharVector.exists (fn c => c = #"\\") raw then the (String.fromString raw) else raw;
          in (S (rename str), j + 1) end
        else if is_digit (get i) then
          let val j = word i in (N (the (Int.fromString (String.substring (s, i, j - i)))), j) end
        else
          let val j = word i in
            if j = i then raise Bad ("character " ^ Int.toString i) else (R (String.substring (s, i, j - i)), j)
          end
      end
    and trees i acc =
      let val i = skip i in
        if get i = #")" then (rev acc, i)
        else if i >= n then raise Bad "end"
        else let val (t, j) = tree i in trees j (t :: acc) end
      end;
  in tree end;

end;


(* conversion, with the tables of files, types and values *)

type tables =
  {files: string Inttab.table Unsynchronized.ref, types: ty Inttab.table Unsynchronized.ref,
    values: value Inttab.table Unsynchronized.ref};

fun new_tables () : tables =
  {files = Unsynchronized.ref Inttab.empty, types = Unsynchronized.ref Inttab.empty,
    values = Unsynchronized.ref Inttab.empty};

local

fun number s = the (Int.fromString (String.extract (s, 1, NONE)));

fun bad what (T (tag, _)) = raise Bad (what ^ ": " ^ tag)
  | bad what (N n) = raise Bad (what ^ ": " ^ Int.toString n)
  | bad what (S s) = raise Bad (what ^ ": " ^ quote s)
  | bad what (R s) = raise Bad (what ^ ": " ^ s);

fun conv ({files, types, values}: tables) =
  let
    fun table refs def t =
      (case t of
        T (_, [N n, x]) => let val y = def n x in refs := Inttab.update (n, y) (! refs); y end
      | R r => (case Inttab.lookup (! refs) (number r) of SOME y => y | NONE => raise Bad ("reference " ^ r))
      | _ => bad "table" t);

    fun file t = table files (fn _ => fn S s => s | t => bad "file" t) t;

    fun make_ty t =
      (case t of
        T ("V", [N n, N eq]) => TVar (n, eq = 1)
      | T ("C", S name :: S desc :: S f :: N l :: N _ :: args) =>
          TCon (name, if f = "Standard Basis" then desc else desc ^ "@" ^ f ^ ":" ^ Int.toString l, map make_ty args)
      | T ("F", [a, b]) => TFun (make_ty a, make_ty b)
      | T ("R", fields) => TRec (make_fields fields)
      | T ("X", fields) => TRec (make_fields fields)
      | T ("O", l) => TOver (names l)
      | T _ => TBad
      | _ => bad "type" t)
    and make_fields (S lab :: t :: rest) = (lab, make_ty t) :: make_fields rest
      | make_fields _ = []
    and names (S _ :: S desc :: _ :: _ :: _ :: rest) = desc :: names rest
      | names _ = [];
    fun ty t = table types (K make_ty) t;

    fun make_value n t =
      (case t of
        T (q, rest) =>
          let
            val name = the (String.fromString (String.substring (q, 1, String.size q - 2)));
            val (class, rest) =
              (case rest of
                R "v" :: r => (CVal, r)
              | R "p" :: r => (CPat, r)
              | R "x" :: N k :: r => (CExn k, r)
              | R "c" :: N k :: N total :: r => (CCon (k, total), r)
              | _ => bad "class" t);
            val (access, rest) = (case rest of R a :: r => (a, r) | _ => bad "access" t);
            fun decl (R "D" :: S f :: N l :: N p :: _) = SOME (f, l, p)
              | decl (R _ :: S _ :: N _ :: N _ :: r) = decl r
              | decl _ = NONE;
          in {name = name, class = class, access = access, decl = decl rest, uid = n} end
      | _ => bad "value" t);
    fun value t = table values make_value t;

    fun loc f (N l1) (N p1) (N l2) (N p2) : loc = {file = file f, l1 = l1, p1 = p1, l2 = l2, p2 = p2}
      | loc f _ _ _ _ = bad "location" f;

    fun str (S s) = s | str t = bad "string" t;
    fun list (T ("", l)) = l | list t = bad "list" t;

    (*The children are converted from left to right, since the first use of a file, type or value defines it.*)
    fun mapl f [] = [] | mapl f (x :: xs) = let val y = f x in y :: mapl f xs end;

    fun iface t =
      let
        val l = list t;
        fun item (T ("v", [n, v, t])) (vs, ss) = let val n = str n; val v = value v; val t = ty t in ((n, v, t) :: vs, ss) end
          | item (T ("s", [n, i])) (vs, ss) = let val n = str n; val i = iface i in (vs, (n, i) :: ss) end
          | item t _ = bad "interface" t;
        val (vs, ss) = fold item l ([], []);
      in Iface {vals = rev vs, strs = rev ss} end;

    fun exp t =
      (case t of
        T ("Empty", _) => Empty
      | T (tag, f :: a :: b :: c :: d :: rest) =>
          let val l = loc f a b c d in
            (case (tag, rest) of
              ("Id", [n, t, v]) => let val n = str n; val t = ty t; val v = value v in Id (l, n, t, v) end
            | ("Lit", [k, s, t]) => Lit (l, str k, str s, ty t)
            | ("App", [N i, t, f, x]) => let val t = ty t; val f = exp f; val x = exp x in App (l, i = 1, t, f, x) end
            | ("If", [a, b, c]) => let val a = exp a; val b = exp b; val c = exp c in If (l, a, b, c) end
            | ("Tup", t :: es) => let val t = ty t in Tup (l, t, mapl exp es) end
            | ("Con", [e]) => Con (l, exp e)
            | ("As", [a, b]) => let val a = exp a; val b = exp b in As (l, a, b) end
            | ("Fn", t :: ms) => let val t = ty t in Fn (l, t, mapl match ms) end
            | ("Let", [ds, es, vs]) =>
                let val ds = mapl dec (list ds); val es = mapl exp (list es); val _ = mapl value (list vs) in Let (l, ds, es) end
            | ("Seq", es) => Seq (l, mapl exp es)
            | ("Raise", [e]) => Raise (l, exp e)
            | ("Handle", e :: ms) => let val e = exp e in Handle (l, e, mapl match ms) end
            | ("While", [a, b]) => let val a = exp a; val b = exp b in While (l, a, b) end
            | ("Case", t :: e :: ms) => let val t = ty t; val e = exp e in Case (l, t, e, mapl match ms) end
            | ("And", [a, b]) => let val a = exp a; val b = exp b in And (l, a, b) end
            | ("Or", [a, b]) => let val a = exp a; val b = exp b in Or (l, a, b) end
            | ("Rec", N i :: t :: fs) =>
                let
                  val t = ty t;
                  fun fields (n :: e :: r) = let val n = str n; val e = exp e in (n, e) :: fields r end
                    | fields _ = [];
                in Rec (l, i = 1, t, fields fs) end
            | ("Sel", [n, t1, t2]) => let val n = str n; val t1 = ty t1; val t2 = ty t2 in Sel (l, n, t1, t2) end
            | ("List", t :: es) => let val t = ty t in List (l, t, mapl exp es) end
            | ("Wild", []) => Wild l
            | ("Unit", []) => Unit l
            | ("Par", [e]) => Par (l, exp e)
            | _ => bad "expression" t)
          end
      | _ => bad "expression" t)

    and match (T ("M", [f, a, b, c, d, p, e])) = let val l = loc f a b c d; val p = exp p; val e = exp e in (l, p, e) end
      | match t = bad "match" t

    and constr (T ("T", n :: cs)) =
          let
            val n = str n;
            fun cons (v :: t :: r) = let val v = value v; val t = ty t in (v, t) :: cons r end
              | cons _ = [];
          in (n, cons cs) end
      | constr t = bad "datatype" t

    and dec t =
      (case t of
        T (tag, f :: a :: b :: c :: d :: rest) =>
          (case (tag, rest) of
            ("Val", bs) =>
              let
                val l = loc f a b c d;
                fun bind (T ("Vb", [f, a, b, c, d, N r, p, e])) =
                      let val l = loc f a b c d; val p = exp p; val e = exp e in (l, r = 1, p, e) end
                  | bind t = bad "binding" t;
              in Val (l, mapl bind bs) end
          | ("Fun", bs) =>
              let
                val l = loc f a b c d;
                fun clause (T ("Cl", [f, a, b, c, d, n, f', a', b', c', d', N _, args, e])) =
                      let
                        val l = loc f a b c d;
                        val n = str n;
                        val _ = loc f' a' b' c' d';
                        val args = mapl exp (list args);
                        val e = exp e;
                      in {loc = l, name = n, args = args, body = e} end
                  | clause t = bad "clause" t;
                fun bind (T ("Fb", f :: a :: b :: c :: d :: N n :: v :: t :: r :: cs)) =
                      let val l = loc f a b c d; val v = value v; val t = ty t; val r = ty r in
                        {loc = l, arity = n, value = v, ty = t, res = r, clauses = mapl clause cs}
                      end
                  | bind t = bad "function" t;
              in Fun (l, mapl bind bs) end
          | ("Open", [ns, vs, ss]) =>
              let
                val l = loc f a b c d;
                val ns = mapl str (list ns);
                val vs = mapl value (list vs);
                val ss = mapl str (list ss);
              in Open (l, ns, vs, ss) end
          | ("Local", [ds, es, vs]) =>
              let val l = loc f a b c d; val ds = mapl dec (list ds); val es = mapl dec (list es); val _ = mapl value (list vs)
              in Local (l, ds, es) end
          | ("Type", cs) => let val l = loc f a b c d; val _ = mapl constr cs in Type l end
          | ("Datatype", [cs, ds]) =>
              let val l = loc f a b c d; val cs = mapl constr (list cs); val _ = list ds in Datatype (l, cs) end
          | ("Abstype", [cs, ds]) =>
              let val l = loc f a b c d; val cs = mapl constr (list cs); val ds = mapl dec (list ds) in Abstype (l, cs, ds) end
          | ("Repl", [n, m]) => let val l = loc f a b c d in Repl (l, str n, str m) end
          | ("Fix", _) => Fix (loc f a b c d)
          | ("Exn", bs) =>
              let
                val l = loc f a b c d;
                fun bind (T ("Eb", f :: a :: b :: c :: d :: n :: v :: t :: prev)) =
                      let
                        val l = loc f a b c d;
                        val n = str n;
                        val v = value v;
                        val t = ty t;
                        val prev = (case prev of [] => NONE | e :: _ => SOME (exp e));
                      in (l, n, v, t, prev) end
                  | bind t = bad "exception" t;
              in Exn (l, mapl bind bs) end
          | _ => Do (exp t))
      | _ => bad "declaration" t);

    fun strdec t =
      (case t of
        T ("Structure", f :: a :: b :: c :: d :: bs) =>
          let
            val l = loc f a b c d;
            fun bind (T ("Sb", [f, a, b, c, d, n, i, s])) =
                  let val l = loc f a b c d; val n = str n; val i = iface i; val s = strexp s
                  in {loc = l, name = n, iface = i, str = s} end
              | bind t = bad "structure" t;
          in Structure (l, mapl bind bs) end
      | T ("Slocal", [f, a, b, c, d, ds, es]) =>
          let val l = loc f a b c d; val ds = mapl strdec (list ds); val es = mapl strdec (list es) in SLocal (l, ds, es) end
      | _ => Core (dec t))

    and strexp t =
      (case t of
        T ("Sid", [f, a, b, c, d, n]) => let val l = loc f a b c d in Sid (l, str n) end
      | T ("Struct", f :: a :: b :: c :: d :: ds) => let val l = loc f a b c d in Struct (l, mapl strdec ds) end
      | T ("Fapp", [f, a, b, c, d, n, i, r, s]) =>
          let val l = loc f a b c d; val n = str n; val i = iface i; val r = iface r; val s = strexp s in Fapp (l, n, i, r, s) end
      | T ("Scon", [f, a, b, c, d, N opaque, s]) => let val l = loc f a b c d in Scon (l, opaque = 1, strexp s) end
      | _ => bad "structure expression" t);

    fun topdec t =
      (case t of
        T ("Functor", f :: a :: b :: c :: d :: bs) =>
          let
            val l = loc f a b c d;
            fun bind (T ("Fu", [f, a, b, c, d, n, arg, i, r, s])) =
                  let
                    val l = loc f a b c d;
                    val n = str n;
                    val arg = str arg;
                    val i = iface i;
                    val r = iface r;
                    val s = strexp s;
                  in {loc = l, name = n, arg = arg, arg_iface = i, res_iface = r, body = s} end
              | bind t = bad "functor" t;
          in Functor (l, mapl bind bs) end
      | T ("Signature", f :: a :: b :: c :: d :: bs) =>
          let
            val l = loc f a b c d;
            fun bind (T ("Si", [f, a, b, c, d, n, i])) = let val l = loc f a b c d; val n = str n in (l, n, iface i) end
              | bind t = bad "signature" t;
          in Signature (l, mapl bind bs) end
      | _ => Str (strdec t));

    fun item t =
      (case t of
        T ("Program", f :: a :: b :: c :: d :: ds) => let val l = loc f a b c d in Program (l, mapl topdec ds) end
      | T ("Text", [S s]) => Text s
      | _ => bad "item" t);
  in item end;

in val convert = conv end;


(* files *)

(*Calls f on each item of a file, without those of the processes that only watch statistics.*)
fun read_file (tables: tables) name f =
  let
    val stream = TextIO.openIn name;
    val skip = Unsynchronized.ref ([]: string list);
    val seen = Unsynchronized.ref ([]: string list);
    val pid = Unsynchronized.ref "";
    val convert = convert tables;

    fun handle_item lines =
      let val s = String.concat (rev lines) in
        if CharVector.all Char.isSpace s then ()
        else
          (case #1 (parse_tree s 0) of
            T ("Pid", [S p]) => pid := p
          | t =>
              let
                val _ =
                  if member (op =) (! seen) (! pid) then ()
                  else
                    (seen := ! pid :: ! seen;
                      if String.isSubstring "\"src/Pure/ML/ml_statistics.ML\"" s then skip := ! pid :: ! skip else ());
                (*Numbers go on after the state of another process is loaded. Those of the program that loads it are not kept.*)
                val {files, types, values} = tables;
                val old = (! files, ! types, ! values);
                val loads = String.isSubstring "\"PolyML.SaveState.load" s andalso String.isSubstring "/heaps/" s;
              in
                if member (op =) (! skip) (! pid) then () else f (convert t);
                if loads then (files := #1 old; types := #2 old; values := #3 old) else ()
              end)
      end;
    (*An item starts at the beginning of a line with one of three tags.*)
    fun starts line =
      String.isPrefix "(Pid " line orelse String.isPrefix "(Program " line orelse String.isPrefix "(Text " line;
    fun loop lines =
      (case TextIO.inputLine stream of
        NONE => handle_item lines
      | SOME line => if starts line then (handle_item lines; loop [line]) else loop (line :: lines));
  in loop []; TextIO.closeIn stream end;

end;
