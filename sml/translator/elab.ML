(*  Title:      elab.ML

From the typed trees of the ML compiler to the core language. Scoping follows the declarations; everything that
needs types (overloading, equality, records) is taken from the tree.
*)

structure Elab =
struct

open Core;
local open Dump in

(* what a file consists of, in its order *)

datatype item =
  IFun of top
| IEval of cx * int                                  (*evaluated when the file is loaded*)
| IInst of marker * inst option * loc                (*an instance of a functor*)
| INote of loc                                       (*declarations without code: types, signatures, infixes*)
| IData of loc * con list
| IFctor of fctor * item list * loc;

type file = {name: string, items: item list Unsynchronized.ref};


(* state *)

type genv = {env: senv, fctors: fctor Symtab.table};

val used_names = Unsynchronized.ref (Symtab.empty: int Symtab.table);

(*Names of the target that nothing else has.*)
fun unique name =
  (case Symtab.lookup (! used_names) name of
    NONE => (Unsynchronized.change used_names (Symtab.update (name, 1)); name)
  | SOME n => (Unsynchronized.change used_names (Symtab.update (name, n + 1)); unique (name ^ "_" ^ string_of_int (n + 1))));

(*Words that Blood or the runtime uses. The runtime adds its own.*)
val keywords = Unsynchronized.ref (Symtab.make_set
 ["_", "namespace", "priv", "fn", "struct", "enum", "const", "test", "requires", "ensures", "view", "mut", "move", "let",
  "if", "else", "match", "loop", "for", "recur", "continue", "while", "return", "break", "region", "self", "Self", "true",
  "false", "assert", "fail", "try", "provide", "scope", "fork", "all", "race", "quote", "race_ok", "with_timeout", "dyn",
  "buf", "simd", "String", "Substring", "is", "as", "in", "where", "from", "needs", "fails", "catch", "extern", "service",
  "layer", "bundle", "default", "trait", "impl", "type", "linear", "defer", "copy", "errdefer", "shareable", "pub", "prop",
  "vm", "sf", "mem", "str", "bool", "u8", "u16", "u32", "u64", "i8", "i16", "i32", "i64", "f32", "f64", "clone", "K", "V", "Ex", "VM", "apply"]);

(*Functions that exist for each number of values.*)
fun is_numbered s =
  exists (fn p => String.isPrefix p s andalso
    let val rest = String.extract (s, size p, NONE) in rest <> "" andalso forall_string (fn c => c >= "0" andalso c <= "9" orelse c = "_") rest end)
    ["tup", "con", "closure", "extend", "list", "enter", "enter_quiet", "enter_if", "enter_if_quiet", "poll", "waits", "ap_", "look_ap_", "call_", "h", "g", "sg", "a"];

fun symbol c =
  (case c of
    #"!" => "bang" | #"%" => "pct" | #"&" => "amp" | #"$" => "dollar" | #"#" => "hash" | #"+" => "plus" | #"-" => "minus"
  | #"/" => "slash" | #":" => "colon" | #"<" => "lt" | #"=" => "eq" | #">" => "gt" | #"?" => "quest" | #"@" => "at"
  | #"\\" => "bs" | #"~" => "tilde" | #"`" => "bq" | #"^" => "hat" | #"|" => "bar" | #"*" => "times"
  | _ => raise Fail ("symbol " ^ String.str c));

fun is_word s = s <> "" andalso (Char.isAlpha (String.sub (s, 0)) orelse String.sub (s, 0) = #"_" orelse String.sub (s, 0) = #"'");

(*An ML identifier in Blood: primes become underscores, symbols are spelled.*)
fun ident s =
  if is_word s then
    let val t = String.translate (fn #"'" => "_" | c => String.str c) s
    in if t = "_" then "it" else if Symtab.defined (! keywords) t orelse is_numbered t then t ^ "_" else t end
  else space_implode "_" (map symbol (String.explode s));

(*Constructors without a structure would be taken for variables.*)
fun con_ident s = ident s;

(*overloaded operators: operator and type, and what the basis library or a structure defined for them*)
val overloads = Unsynchronized.ref (Symtab.empty: ent Symtab.table);


(* what is printed by type *)

(*Constructors of datatypes: arguments of the type, and for each constructor its name in ML and its type.*)
val type_cons = Unsynchronized.ref (Symtab.empty: (string list * (string * con * ty) list) Symtab.table);
(*Places of the printers that are installed when the program runs. NONE: by a functor, which is not supported.*)
val printers = Unsynchronized.ref (Symtab.empty: top option Symtab.table);
val first_slot = 16;
val global_slots = Unsynchronized.ref 0;
val current_functor = Unsynchronized.ref (NONE: fctor option);

fun install_printer ty f =
  (case ty of
    TFun (TFun (_, TFun (_, TFun (TCon (name, id, _), _))), _) =>
      if is_some (! current_functor)
      then (drop_part "a printer that a functor installs, which is not supported" f; Unsynchronized.change printers (Symtab.map_default (id, NONE) I); XUnit)
      else
        let
          fun new () =
            let val n = ! global_slots in
              global_slots := n + 1;
              Top {id = new_id (), name = unique ("Printer." ^ ident name), owner = NONE, def = Unsynchronized.ref (Slot n), ty = TBad, loc = no_loc}
            end;
          val top = (case Symtab.lookup (! printers) id of SOME (SOME t) => t | _ => new ());
          val _ = Unsynchronized.change printers (Symtab.update (id, SOME top));
        in XSet (top, NONE, f) end
  | _ => XUnit);

(*The number of a type when the program runs.*)
fun type_number ty =
  (case ! current_functor of
    SOME f => if is_formal_type f ty then XParam (type_param f ty) else XPrim ("TypeNumber", ty, [])
  | NONE => XPrim ("TypeNumber", ty, []));

(*The identity of a new exception holds a function that prints its argument.*)
fun exception_id name ty =
  (case ty of
    TFun (a, _) =>
      let
        val x = new_var "x" RV false;
        val d = new_var "depth" RV true;
        val f = {pars = [PN [x, d]], body = XPrim ("PrettyAt", TBad, [type_number a, XVar x, XVar d]), ret = RV, name = ident name ^ "_print", loc = no_loc}: lam;
      in XCon ({name = "ref", num = 0, nullary = false, flat = 1, nullaries = 0, blocks = 1},
        [XCon ({name = "SOME", num = 0, nullary = false, flat = 1, nullaries = 1, blocks = 1}, [XLam f])]) end
  | _ => XExnId name);


(* structures and values by name *)

fun split_path name =
  (*the last part of a path may be a symbol*)
  let
    fun parts s =
      (case CharVector.findi (fn (_, c) => c = #".") s of
        SOME (i, _) => if is_word s then String.substring (s, 0, i) :: parts (String.extract (s, i + 1, NONE)) else [s]
      | NONE => [s]);
  in parts name end;

fun lookup_str (SEnv {strs, ...}) path =
  (case path of
    [a] => Symtab.lookup strs a
  | a :: rest => (case Symtab.lookup strs a of SOME env => lookup_str env rest | NONE => NONE)
  | [] => NONE);

fun add_val (n, e) (SEnv {vals, strs, typs}) = SEnv {vals = Symtab.update (n, e) vals, strs = strs, typs = typs};
fun add_str (n, s) (SEnv {vals, strs, typs}) = SEnv {vals = vals, strs = Symtab.update (n, s) strs, typs = typs};
fun add_typ (n, cs) (SEnv {vals, strs, typs}) = SEnv {vals = vals, strs = strs, typs = Symtab.update (n, cs) typs};
fun add_env (SEnv {vals = v1, strs = s1, typs = t1}) (SEnv {vals = v2, strs = s2, typs = t2}) =
  (*the first one wins*)
  SEnv {vals = Symtab.merge (K true) (v1, v2), strs = Symtab.merge (K true) (s1, s2), typs = Symtab.merge (K true) (t1, t2)};

fun lookup_typ (SEnv {strs, typs, ...}) path =
  (case path of
    [a] => Symtab.lookup typs a
  | a :: rest => (case Symtab.lookup strs a of SOME env => lookup_typ env rest | NONE => NONE)
  | [] => NONE);


(* the constructors that the compiler knows by itself *)

val nil_con: con = {name = "nil", num = 0, nullary = true, flat = 0, nullaries = 1, blocks = 1};
val cons_con: con = {name = "cons", num = 0, nullary = false, flat = 2, nullaries = 1, blocks = 1};
val ref_con: con = {name = "ref", num = 0, nullary = false, flat = 1, nullaries = 0, blocks = 1};
val none_con: con = {name = "NONE", num = 0, nullary = true, flat = 0, nullaries = 1, blocks = 1};
val some_con: con = {name = "SOME", num = 0, nullary = false, flat = 1, nullaries = 1, blocks = 1};

(*Constructors and exceptions of the initial environment, in structures of the compiler. Exceptions have numbers there.*)
val prim_exns =
 [("Interrupt", 1), ("Fail", 2), ("Thread", 3), ("Conversion", 4), ("Div", 5), ("Overflow", 6), ("Size", 7), ("Subscript", 8),
  ("SysErr", 9), ("Foreign", 10), ("Match", 11), ("Bind", 12), ("XWindows", 13)];

val pretty_cons =
  [("PrettyBlock", 0, 4, 1, 4), ("PrettyBreak", 1, 2, 1, 4), ("PrettyString", 2, 1, 1, 4), ("PrettyStringWithWidth", 3, 2, 1, 4)];

(*Constructors that need a declaration: those of the compiler, and those of datatypes inside of functions.*)
val compiler_cons = Unsynchronized.ref (Symtab.empty: con Symtab.table);
val local_cons = Unsynchronized.ref ([]: con list);

fun prim_ent name (v: value) ty =
  let val base = List.last (split_path name) in
    (case #class v of
      CCon (flat, total) =>
        (case base of
          "nil" => ECon nil_con
        | "::" => ECon cons_con
        | "ref" => ECon ref_con
        | "NONE" => ECon none_con
        | "SOME" => ECon some_con
        | "ContextLocation" => ECon {name = "PolyML.ContextLocation", num = 0, nullary = false, flat = 1, nullaries = 0, blocks = 2}
        | "ContextProperty" => ECon {name = "PolyML.ContextProperty", num = 1, nullary = false, flat = 2, nullaries = 0, blocks = 2}
        | "PrettyLineBreak" => ECon {name = "PolyML.PrettyLineBreak", num = 0, nullary = true, flat = 0, nullaries = 1, blocks = 4}
        | _ =>
            (case find_first (fn (n, _, _, _, _) => n = base) pretty_cons of
              SOME (n, num, flat, nullaries, blocks) =>
                ECon {name = "PolyML." ^ n, num = num, nullary = false, flat = flat, nullaries = nullaries, blocks = blocks}
            | NONE =>
                (*Constructors of the compiler's own types never meet a value: there is no compiler here.*)
                let
                  val c = {name = "PolyML." ^ ident base, num = 100 + size base, nullary = flat = 0, flat = Int.max (flat, 0),
                    nullaries = 1, blocks = total};
                in Unsynchronized.change compiler_cons (Symtab.update (#name c, c)); ECon c end))
    | CExn k =>
        (case AList.lookup (op =) prim_exns base of
          SOME n => EExn (XInt n, base, k > 0)
        | NONE => raise Error ("unknown exception " ^ name, no_loc))
    | _ => EPrim (name, ty))
  end;

fun find_val env name (v: value) ty loc =
  (case lookup_path env (split_path name) of
    SOME ent => ent
  | NONE =>
      (case #decl v of
        SOME ("Standard Basis", _, _) => prim_ent name v ty
      | _ => raise Error ("unknown name " ^ name, loc)));

(*The number of arguments of a primitive. Those that take anything take a tuple as one value.*)
fun prim_size n ty =
  if member (op =) ["unsafeCast", "touch", "isShort", "clearMutableBit", "memoryCellLength", "ref.get"] (List.last (split_path n))
  then 1
  else (case ty of TFun (a, _) => if is_unit a then 0 else ty_size a | _ => 1);

(*datatypes of the initial environment*)
val prim_typs =
 [("list", [("nil", nil_con), ("::", cons_con)]), ("ref", [("ref", ref_con)]), ("option", [("NONE", none_con), ("SOME", some_con)]),
  ("bool", []),
  ("pretty",
    ("PrettyLineBreak", {name = "PolyML.PrettyLineBreak", num = 0, nullary = true, flat = 0, nullaries = 1, blocks = 4}) ::
      map (fn (n, num, flat, nullaries, blocks) =>
        (n, {name = "PolyML." ^ n, num = num, nullary = false, flat = flat, nullaries = nullaries, blocks = blocks})) pretty_cons),
  ("context",
    [("ContextLocation", {name = "PolyML.ContextLocation", num = 0, nullary = false, flat = 1, nullaries = 0, blocks = 2}),
     ("ContextProperty", {name = "PolyML.ContextProperty", num = 1, nullary = false, flat = 2, nullaries = 0, blocks = 2})])]: (string * (string * con) list) list;


(* equality *)

fun eq_prim ty =
  (case ty of
    TCon (_, "IntInf.int", _) => "eq.int"
  | TCon (_, "string", _) => "eq.string"
  | TCon (_, "bool", _) => "eq.bool"
  | TCon (_, "ref", _) => "eq.imm"
  | TCon (_, "Array.array", _) => "eq.imm"
  | TCon (_, "Array2.array", _) => "eq.imm"
  | TCon (_, "byteArray", _) => "eq.imm"
  | _ => if imm_ty ty then "eq.imm" else "eq");

fun arg_ty (TFun (TRec [(_, a), _], _)) = a
  | arg_ty (TFun (a, _)) = a
  | arg_ty _ = TBad;

(*Primitives that depend on the whole type of their argument, not only on its constructor.*)
fun prim_desc n ty =
  (case (n, ty) of
    ("OGetPretty", TFun (TRec [(_, a), _], _)) => full_ty a
  | ("OMakeString", TFun (a, _)) => full_ty a
  | ("TypeNumber", _) => full_ty ty
  | _ => (case arg_ty ty of TCon (_, d, _) => d | TOver l => Dump.default_type l | _ => "?"));

fun ty_desc ty = (case ty of TCon (_, d, _) => d | TOver l => Dump.default_type l | _ => "?");

(*A type behind a signature has another description, but it comes from the same file.*)
fun ty_file d =
  (case first_field "@" d of
    SOME (_, rest) => (case first_field ":" rest of SOME (f, _) => "@" ^ f | NONE => d)
  | NONE => d);

(*An identifier that the compiler resolved by its type.*)
fun overloaded name ty loc =
  (case name of
    "=" => EPrim (eq_prim (arg_ty ty), ty)
  | "<>" => EPrim ("n" ^ eq_prim (arg_ty ty), ty)
  | _ =>
      let val d = ty_desc (arg_ty ty) in
        (case Symtab.lookup (! overloads) (name ^ " " ^ d) of
          SOME ent => ent
        | NONE =>
        (case Symtab.lookup (! overloads) (name ^ " " ^ ty_file d) of
          SOME ent => ent
        | NONE =>
            if member (op =) ["IntInf.int", "FixedInt.int", "word", "char", "real", "LargeWord.word"] d
            then EPrim (d ^ "." ^ name, ty)
            else raise Error ("overloaded " ^ name ^ " at " ^ d, loc)))
      end);


(* expressions *)

(*Printing gets the number of the type as an argument.*)
fun typed_prim n ty =
  (case (n, ty) of
    ("OGetPretty", TFun (TRec [(_, a), _], _)) =>
      let val x = new_var "x" RV false; val d = new_var "depth" RV true
      in XLam {pars = [PN [x, d]], body = XPrim ("PrettyAt", TBad, [type_number a, XVar x, XVar d]), ret = RV, name = "pretty", loc = no_loc} end
  | ("OMakeString", TFun (a, _)) =>
      let val x = new_var "x" RV false
      in XLam {pars = [P1 x], body = XPrim ("MakeStringAt", TBad, [type_number a, XVar x]), ret = RV, name = "make_string", loc = no_loc} end
  | _ => XPrimRef (n, ty));

(*Whether some handler catches every exception. Isabelle refuses such a program in a theory.*)
val catches_all = Unsynchronized.ref false;

fun strip e = (case e of Par (_, e) => strip e | Con (_, e) => strip e | _ => e);

(*Whether evaluating it can neither fail nor have an effect, nor depend on one.*)
fun simple e =
  (case e of
    XVar _ => true | XTop _ => true | XParam _ => true | XInt _ => true | XChr _ => true | XWord _ => true | XLarge _ => true
  | XReal _ => true | XStr _ => true | XBool _ => true | XUnit => true | XCon0 _ => true | XPrimRef _ => true | XLam _ => true
  | XCon ({name = "ref", ...}, _) => false
  | XCon (_, es) => forall simple es
  | XTuple es => forall simple es
  | XList es => forall simple es
  | XSel (_, e) => simple e
  | XExn (i, _, e) => simple i andalso simple e
  | _ => false);

fun let_var name ty = new_var (ident name) (rep_of ty) (no_ref ty);

fun record_index fs lab loc =
  (case find_index (fn (l, _) => l = lab) (sort (fn ((a, _), (b, _)) => label_ord (a, b)) fs) of
    ~1 => raise Error ("record label " ^ lab, loc)
  | i => i);
fun sorted_fields fs = sort (fn ((a, _), (b, _)) => label_ord (a, b)) fs;

(*word constants of the types that the basis library builds from others*)
fun word_const ty n loc =
  (case ty_desc ty of
    "word" => XWord n
  | "IntInf.int" => XWord n  (*never resolved*)
  | "LargeWord.word" => XLarge n
  | d => if String.isPrefix "Word8." d orelse String.isPrefix "word@" d then XWord n else raise Error ("word constant of type " ^ d, loc));

fun parse_int s =
  let val s' = String.translate (fn #"_" => "" | c => String.str c) s in
    if String.isPrefix "0x" s' then the (StringCvt.scanString (Int.scan StringCvt.HEX) (String.extract (s', 2, NONE)))
    else if String.isPrefix "~0x" s' then ~ (the (StringCvt.scanString (Int.scan StringCvt.HEX) (String.extract (s', 3, NONE))))
    else the (Int.fromString s')
  end;
fun parse_word s =
  if String.isPrefix "0wx" s then the (StringCvt.scanString (Int.scan StringCvt.HEX) (String.extract (s, 3, NONE)))
  else the (Int.fromString (String.extract (s, 2, NONE)));

(*The tree has the text of a constant between its quotes.*)
fun unescape s loc =
  let
    fun go [] acc = rev acc
      | go (#"\\" :: c :: cs) acc =
          (case c of
            #"n" => go cs (#"\n" :: acc) | #"t" => go cs (#"\t" :: acc) | #"r" => go cs (#"\r" :: acc)
          | #"a" => go cs (#"\a" :: acc) | #"b" => go cs (#"\b" :: acc) | #"v" => go cs (#"\v" :: acc) | #"f" => go cs (#"\f" :: acc)
          | #"\\" => go cs (#"\\" :: acc) | #"\"" => go cs (#"\"" :: acc)
          | #"u" => go (drop 4 cs) (Char.chr (the (StringCvt.scanString (Int.scan StringCvt.HEX) (String.implode (take 4 cs)))) :: acc)
          | #"^" => (case cs of d :: cs => go cs (Char.chr (Char.ord d - 64) :: acc) | _ => raise Error ("string constant", loc))
          | _ =>
              if Char.isDigit c then
                (case cs of
                  d :: e :: cs => go cs (Char.chr (the (Int.fromString (String.implode [c, d, e]))) :: acc)
                | _ => raise Error ("string constant", loc))
              else if Char.isSpace c then
                let fun skip (#"\\" :: cs) = cs | skip (_ :: cs) = skip cs | skip [] = raise Error ("string constant", loc)
                in go (skip cs) acc end
              else raise Error ("string constant " ^ s, loc))
      | go (c :: cs) acc = go cs (c :: acc);
  in String.implode (go (String.explode s) []) end;

fun literal conv s ty loc =
  (case conv of
    "convInt" =>
      (case ty_desc ty of
        "IntInf.int" => XInt (parse_int s)
      | "FixedInt.int" => XInt (parse_int s)
      | "word" => XWord (parse_int s)
      | "real" => XReal s
      | "?" => XInt (parse_int s)
      | d => raise Error ("integer constant of type " ^ d, loc))
  | "convWord" => word_const ty (parse_word s) loc
  | "convChar" => XChr (Char.ord (String.sub (unescape s loc, 0)))
  | "convString" => XStr (unescape s loc)
  | "convReal" => XReal s
  | _ => raise Error ("constant " ^ conv, loc));


(** patterns **)

(*Answers the pattern and the environment with its variables. Names that the program does not give are "x".*)

fun elab_pat env p (acc: (string * ent) list) =
  (case p of
    Wild _ => (PWild, acc)
  | Unit _ => (PWild, acc)
  | Par (_, p) => elab_pat env p acc
  | Con (_, p) => elab_pat env p acc
  | Id (loc, n, ty, v) =>
      (case (n, #class v) of
        ("true", CCon _) => (PBool true, acc)
      | ("false", CCon _) => (PBool false, acc)
      | (_, CCon _) =>
          (case find_val env n v ty loc of ECon c => (PCon (c, [], NONE), acc) | _ => raise Error ("constructor " ^ n, loc))
      | (_, CExn _) =>
          (case find_val env n v ty loc of EExn (i, m, _) => (PExn (i, m, NONE), acc) | _ => raise Error ("exception " ^ n, loc))
      | _ =>
          let val x = new_var (ident n) RV (no_ref ty)  (*fields have the general representation*)
          in (PVar x, (n, EVar x) :: acc) end)
  | Lit (loc, conv, s, ty) =>
      ((case literal conv s ty loc of
        XInt n => PInt n | XWord n => PWord n | XLarge n => PLarge n | XChr n => PChr n | XStr s => PStr s
      | _ => raise Error ("constant in pattern", loc)), acc)
  | App (loc, _, _, f, arg) =>
      (case strip f of
        Id (_, n, ty, v) =>
          (case find_val env n v ty loc of
            ECon {name = "ref", ...} => let val (q, acc) = elab_pat env arg acc in (PRef q, acc) end
          | ECon c => let val ((ps, whole), acc) = elab_fields env (#flat c) arg acc in (PCon (c, ps, whole), acc) end
          | EExn (i, m, _) => let val (q, acc) = elab_pat env arg acc in (PExn (i, m, SOME q), acc) end
          | _ => raise Error ("pattern " ^ n, loc))
      | _ => raise Error ("pattern", loc))
  | As (_, x, p) =>
      let
        val (px, acc) = elab_pat env x acc;
        val (q, acc) = elab_pat env p acc;
      in (case px of PVar v => (PAs (v, q), acc) | _ => raise Error ("layered pattern", loc_of p)) end
  | Tup (_, _, ps) => let val (qs, acc) = fold_map (elab_pat env) ps acc in (PTuple qs, acc) end
  | List (_, _, ps) =>
      let val (qs, acc) = fold_map (elab_pat env) ps acc
      in (fold_rev (fn q => fn r => PCon (cons_con, [q, r], NONE)) qs (PCon (nil_con, [], NONE)), acc) end
  | Rec (loc, _, ty, fields) =>
      let
        val all = (case ty of TRec fs => sorted_fields fs | _ => raise Error ("record type", loc));
        val (qs, acc) = fold_map (fn (l, p) => fn acc => let val (q, acc) = elab_pat env p acc in ((l, q), acc) end) fields acc;
      in
        (case qs of
          [] => if length all < 2 then (PWild, acc) else (PTuple (map (K PWild) all), acc)
        | [(_, q)] => if length all = 1 then (q, acc) else (PTuple (map (fn (l, _) => the_default PWild (AList.lookup (op =) qs l)) all), acc)
        | _ => (PTuple (map (fn (l, _) => the_default PWild (AList.lookup (op =) qs l)) all), acc))
      end
  | _ => raise Error ("pattern", loc_of p))

(*The argument of a constructor with n fields.*)
and elab_fields env n p acc =
  if n = 1 then let val (q, acc) = elab_pat env p acc in (([q], NONE), acc) end
  else
    let
      val (q, acc) = elab_pat env p acc;
      val same = Unsynchronized.ref ([]: (var * var) list);  (*other names of the whole tuple*)
      fun fields q =
        (case q of
          PTuple qs => (qs, NONE)
        | PWild => (replicate n PWild, NONE)
        | PVar v => (map (fn i => PVar (new_var (#name v ^ string_of_int i) RV false)) (1 upto n), SOME v)
        | PAs (v, q) =>
            (case fields q of
              (qs, NONE) =>
                let
                  (*every field needs a name, so that the tuple can be made*)
                  fun name i (q as PVar _) = q
                    | name i (q as PAs _) = q
                    | name i PWild = PVar (new_var (#name v ^ string_of_int i) RV false)
                    | name i q = PAs (new_var (#name v ^ string_of_int i) RV false, q);
                in (map2 name (1 upto n) qs, SOME v) end
            | (qs, SOME w) => (Unsynchronized.change same (cons (w, v)); (qs, SOME v)))
        | _ => raise Error ("fields of a constructor", loc_of p));
      val res = fields q;
      fun alias (w, v) = map (fn (n, EVar x) => (n, EVar (if eq_var (x, w) then v else x)) | b => b);
    in (res, fold_rev alias (! same) acc) end;

fun read_pat env p acc = let val (q, acc) = elab_pat env p acc in (comes_tests q; (q, acc)) end;

fun bind_vals acc env = fold add_val (rev acc) env;


(** functions **)

(*Whether all patterns of a column take a tuple of n fields apart.*)
fun column_size ty pats =
  if is_unit ty then SOME 0
  else
    (case get_first (fn PTuple ps => SOME (length ps) | _ => NONE) pats of
      SOME n => if forall (fn PTuple _ => true | PWild => true | _ => false) pats then SOME n else NONE
    | NONE => NONE);

fun split_pat n p = (case p of PTuple ps => ps | _ => replicate n PWild);

(*A name for a parameter: that of the first variable in its column.*)
fun column_var i ty rep pats =
  let
    fun name p = (case p of PVar v => SOME (#name v) | PAs (v, _) => SOME (#name v) | _ => NONE);
    val n = the_default ("x" ^ string_of_int i) (get_first name pats);
  in new_var n rep (no_ref ty) end;

(*Parameters for the columns of a list of clauses, and the clauses on them.*)
fun make_params tys (clauses0: clause list) =
  let
    (*a name for an argument () stands for that*)
    fun unit_names pats =
      map2 (fn ty => fn p => if is_unit ty then pat_vars p else []) tys pats |> flat;
    val clauses = clauses0 |> map (fn {pats, body, line} =>
      {pats = pats, body = fold (fn v => fn b => XLet (v, XUnit, b, 0)) (unit_names pats) body, line = line});
    val cols = map_index (fn (i, ty) => (i, ty, map (fn {pats, ...} => nth pats i) clauses)) tys;
    val count = Unsynchronized.ref 0;
    fun number () = Unsynchronized.inc count;
    val res = cols |> map (fn (_, ty, pats) =>
      (case column_size ty pats of
        SOME n =>
          let
            val fields = (case ty of TRec fs => map #2 (sorted_fields fs) | _ => replicate n TBad);
            val sub = map (split_pat n) pats;
            val vs = map_index (fn (j, t) => column_var (number ()) t RV (map (fn ps => nth ps j) sub)) fields;
          in (PN vs, map XVar vs, sub) end
      | NONE => let val v = column_var (number ()) ty (rep_of ty) pats in (P1 v, [XVar v], map single pats) end));
    val pars = map #1 res;
    val scruts = maps #2 res;
    val clauses' = map_index (fn (i, {body, line, ...}: clause) =>
      {pats = maps (fn (_, _, sub) => nth sub i) res, body = body, line = line}) clauses;
  in (pars, scruts, clauses') end;


(** expressions **)

(*Everything that is read here is noted (comes), and has to be in what the outermost call answers.*)
fun elab env e =
  (case e of
    Id (loc, n, ty, v) => let val e = elab_id env loc n ty v in (comes e; e) end
  | Lit (loc, conv, s, ty) => literal conv s ty loc
  | App (loc, _, _, f, arg) => (note_place seen loc; elab_app env loc f arg)
  | If (l, a, b, c) => XIf (elab env a, elab env b, elab env c, #l1 l)
  | Tup (_, _, es) => XTuple (map (elab env) es)
  | Con (_, e) => elab env e
  | As (l, _, _) => raise Error ("layered pattern", l)
  | Fn (loc, ty, ms) => XLam (elab_fn env "fn" loc ty ms)
  | Let (_, ds, es) => elab_let env ds (fn env => elab_seq env es)
  | Seq (_, es) => elab_seq env es
  | Raise (l, e) => (comes_one raising; XRaise (elab env e, l))
  | Handle (l, e, ms) =>
      let
        val _ = comes_one handling;
        val a = elab env e;
        val v = new_var "exn" RV false;
        val _ = Unsynchronized.change handler_places (Inttab.update (#id v, l));
        val _ = if exists (fn (_, p, _) => irrefutable (#1 (elab_pat env p []))) ms then catches_all := true else ();
      in XHandle (a, v, XMatch ([XVar v], map (elab_match env) ms, Reraise, l)) end
  | While (_, a, b) => let val _ = comes_one looping; val a = elab env a in XWhile (a, elab env b) end
  | Case (l, _, e, ms) =>
      let val a = elab env e in match_on [a] (map (elab_match env) ms) Match_Fail l end
  | And (l, a, b) => let val a = elab env a in XIf (a, elab env b, XBool false, #l1 l) end
  | Or (l, a, b) => let val a = elab env a in XIf (a, XBool true, elab env b, #l1 l) end
  | Rec (loc, _, ty, fields) =>
      (case fields of
        [] => XUnit
      | [(_, e)] => elab env e  (*a record with one field is that field*)
      | _ =>
          let
            (*evaluated in the order of the text, stored in the order of the labels*)
            val es = map (apsnd (elab env)) fields;
            val labels = map #1 (sorted_fields (map (fn (l, _) => (l, TBad)) fields));
          in
            if forall (simple o #2) es orelse map #1 fields = labels then XTuple (map (the o AList.lookup (op =) es) labels)
            else
              let
                val vs = map (fn (l, _) => (l, new_var (ident l) RV false)) es;
              in fold_rev (fn ((_, e), (_, v)) => fn b => XLet (v, e, b, 0)) (es ~~ vs)
                (XTuple (map (XVar o the o AList.lookup (op =) vs) labels)) end
          end)
  | Sel (loc, lab, TRec fs, _) =>
      let val v = new_var "r" RV false
      in XLam {pars = [P1 v], body = if length fs = 1 then XVar v else XSel (record_index fs lab loc, XVar v), ret = RV, name = "sel", loc = loc} end
  | Sel (loc, _, _, _) => raise Error ("record selector", loc)
  | List (_, _, es) => if null es then XCon0 nil_con else XList (map (elab env) es)
  | Wild l => raise Error ("wildcard", l)
  | Unit _ => XUnit
  | Par (_, e) => elab env e
  | Empty => raise Error ("empty expression", no_loc))

and elab_id env loc n ty v =
  if n = "true" then XBool true
  else if n = "false" then XBool false
  else if String.isPrefix "O" (#access v) then
    (case #access v of
      "OTypeDep" => ent_cx (overloaded n ty loc)
    | "OEqual" => ent_cx (overloaded n ty loc)
    | "ONotEqual" => ent_cx (overloaded n ty loc)
    | acc => typed_prim acc ty)
  else
    (case find_val env n v ty loc of
      EPrim (m, TBad) => typed_prim m ty  (*from an opened structure*)
    | ent => ent_cx ent)

and elab_seq env es =
  (case es of
    [e] => elab env e
  | e :: es => let val a = elab env e in XSeq (a, elab_seq env es, #l1 (loc_of (hd es))) end
  | [] => XUnit)

and elab_app env loc f arg =
  let
    val a = elab env f;
    val b = elab env arg;
    val _ = comes_one argument;
  in
    (case a of
      XPrimRef (n, _) =>
        if String.isPrefix "RunCall.rtsCall" n orelse String.isPrefix "Real.rtsCall" n orelse String.isPrefix "rtsCall" n then
          (case (b, elab_type_of f) of
            (XStr s, TFun (_, ty)) => (goes a; goes_arguments 1; comes (XPrimRef (s, ty)); XPrimRef (s, ty))
          | _ => raise Error ("call of the runtime system", loc))
        else if n = "OAddPretty" then (goes a; goes_arguments 1; install_printer (elab_type_of f) b)
        else XApp (a, [b])
    | XApp (g, bs) => XApp (g, bs @ [b])
    | _ => XApp (a, [b]))
  end

and elab_type_of e = (case strip e of Id (_, _, ty, _) => ty | _ => TBad)

and elab_match env (loc, p, e) : clause =
  let val (q, acc) = read_pat env p []
  in {pats = [q], body = elab (bind_vals acc env) e, line = #l1 loc} end

(*A match on expressions that are evaluated first. A tuple that is taken apart at once is never made.*)
and match_on es clauses k loc =
  let
    val cols = map_index (fn (i, e) => (e, map (fn {pats, ...}: clause => nth pats i) clauses)) es;
    fun split (e, pats) =
      (case e of
        XTuple es =>
          if forall (fn PTuple _ => true | PWild => true | _ => false) pats
          then let val sub = map (split_pat (length es)) pats in maps split (map_index (fn (j, e) => (e, map (fn ps => nth ps j) sub)) es) end
          else [(e, pats)]
      | _ => [(e, pats)]);
    val cols' = maps split cols;
    val clauses' = map_index (fn (i, {body, line, ...}: clause) =>
      {pats = map (fn (_, pats) => nth pats i) cols', body = body, line = line}) clauses;
  in XMatch (map #1 cols', clauses', k, loc) end

and elab_fn env name loc ty ms : lam =
  let
    val (a, r) = (case ty of TFun (a, r) => (a, r) | _ => (TBad, TBad));
    val clauses = map (elab_match env) ms;
  in make_lam name loc [a] (rep_of r) clauses end

(*Functions of functions are one function with several arguments if nothing happens between the arguments.*)
and make_lam name loc tys ret (clauses: clause list) : lam =
  let
    val (pars, scruts, clauses') = make_params tys clauses;
    fun is_wild p = (case p of PWild => true | _ => false);
    fun this body : lam = {pars = pars, body = body, ret = ret, name = name, loc = loc};
    fun one pars2 body ret2 : lam = {pars = pars @ pars2, body = body, ret = ret2, name = name, loc = loc};
  in
    (case clauses' of
      [{pats, body, line}] =>
        (case (forall is_wild pats, body) of
          (true, XLam {pars = pars2, body = body2, ret = ret2, ...}) => one pars2 body2 ret2
        | (true, _) => this body
        | (false, XLam {pars = pars2, body = body2, ret = ret2, ...}) =>
            (*a reference is read when it is matched, which may not wait for more arguments*)
            if forall irrefutable pats andalso not (exists reads_ref pats)
            then one pars2 (XMatch (scruts, [{pats = pats, body = body2, line = line}], Match_Fail, loc)) ret2
            else this (XMatch (scruts, clauses', Match_Fail, loc))
        | _ => this (XMatch (scruts, clauses', Match_Fail, loc)))
    | _ => this (XMatch (scruts, clauses', Match_Fail, loc)))
  end

and elab_fbind env ({loc, arity, ty, res, clauses, value, ...}: fbind) : lam =
  let
    val (tys, _) = strip_fun ty;
    val tys = take arity tys;
    val _ = if length tys = arity then () else raise Error ("arity of " ^ #name value ^ ": " ^ string_of_int arity ^ ", type " ^ full_ty ty, loc);
    fun clause {loc, args, body, ...} : clause =
      let val (qs, acc) = fold_map (read_pat env) args []
      in {pats = qs, body = elab (bind_vals acc env) body, line = #l1 loc} end;
    val clauses' = map clause clauses;
    val (pars, scruts, clauses'') = make_params tys clauses';
    val body =
      (case clauses'' of
        [{pats, body, ...}] => if forall (fn PWild => true | _ => false) pats then body else XMatch (scruts, clauses'', Match_Fail, loc)
      | _ => XMatch (scruts, clauses'', Match_Fail, loc));
  in {pars = pars, body = body, ret = rep_of res, name = ident (#name value), loc = loc} end

(*Declarations inside of an expression; body gets the environment with them.*)
and elab_let env [] body = body env
  | elab_let env (d :: ds) body = elab_dec env d (fn env => elab_let env ds body)

and elab_dec env d body =
  (case d of
    Val (loc, binds) =>
      let
        val recs = filter #2 binds;
        (*all right hand sides are evaluated before any name is visible*)
        fun bind [] env' = body env'
          | bind ((l, false, p, e) :: rest) env' =
              (case (strip p, strip e) of
                (Id (_, n, ty, v), e') =>
                  (case #class v of
                    CCon _ => bind_pat l p e rest env'
                  | CExn _ => bind_pat l p e rest env'
                  | _ =>
                      let
                        val x = let_var n ty;
                        val a = (case e' of Fn (l, ty, ms) => XLam (elab_fn env (ident n) l ty ms) | _ => elab env e);
                      in XLet (x, a, bind rest (add_val (n, EVar x) env'), #l1 l) end)
              | (Wild _, _) => let val a = elab env e in XSeq (a, bind rest env', #l1 l) end
              | (Unit _, _) => let val a = elab env e in XSeq (a, bind rest env', #l1 l) end
              | _ => bind_pat l p e rest env')
          | bind _ _ = raise Error ("recursive value", loc)
        and bind_pat l p e rest env' =
          let
            val a = elab env e;
            val (q, acc) = read_pat env p [];
            val b = bind rest (bind_vals acc env');
          in match_on [a] [{pats = [q], body = b, line = #l1 l}] Bind_Fail l end;
      in
        if null recs then bind binds env
        else
          let
            val fs = binds |> map (fn (l, _, p, e) =>
              (case (strip p, strip e) of
                (Id (_, n, ty, _), Fn (l, ty', ms)) => (n, new_var (ident n) RV false, (l, ty', ms))
              | _ => raise Error ("recursive value", l)));
            val env' = fold (fn (n, x, _) => add_val (n, EVar x)) fs env;
          in XFix (map (fn (n, x, (l, ty, ms)) => (x, elab_fn env' (ident n) l ty ms)) fs, body env', #l1 loc) end
      end
  | Fun (loc, binds) =>
      let
        val vs = map (fn {value, ...} => (#name value, new_var (ident (#name value)) RV false)) binds;
        val env' = fold (fn (n, x) => add_val (n, EVar x)) vs env;
        val lams = map (elab_fbind env') binds;
      in XFix (map #2 vs ~~ lams, body env', #l1 loc) end
  | Open (loc, names, vs, _) => body (fold (open_str loc vs) names env)
  | Local (_, ds1, ds2) =>
      (*names of the first part do not reach the body, but there they cannot do harm: they are hidden again*)
      elab_let env ds1 (fn env1 => elab_let env1 ds2 (fn env2 => body (hide env env1 env2)))
  | Type _ => body env
  | Fix _ => body env
  | Datatype (_, dts) => body (fold (add_datatype "") dts env)
  | Abstype (_, dts, ds) =>
      let val env' = fold (add_datatype "") dts env
      in elab_let env' ds (fn env2 => body (hide env env' env2)) end
  | Repl (loc, new, old) => body (replicate_type loc new old env)
  | Exn (loc, l) =>
      let
        fun bind [] env' = body env'
          | bind ((l, n, v, ty, NONE) :: rest) env' =
              let val x = new_var (ident n) RV false
              in XLet (x, exception_id n ty, bind rest (add_val (n, EExn (XVar x, n, is_fun ty)) env'), #l1 l) end
          | bind ((l, n, _, _, SOME e) :: rest) env' = bind rest (add_val (n, exn_alias env e l) env');
      in bind l env end
  | Do e => raise Error ("expression as declaration", loc_of e))

and is_fun (TFun _) = true | is_fun _ = false

and exn_alias env e loc =
  (case strip e of
    Id (_, n, ty, v) =>
      (case find_val env n v ty loc of ent as EExn _ => ent | _ => raise Error ("exception " ^ n, loc))
  | _ => raise Error ("exception", loc))

(*Names of env2 that were declared after env1, on top of env.*)
and hide (SEnv {vals = v0, strs = s0, typs = t0}) (SEnv {vals = v1, strs = s1, typs = t1}) (SEnv {vals = v2, strs = s2, typs = t2}) =
  let
    fun new tab1 tab2 tab0 =
      Symtab.fold (fn (n, e) =>
        if (case Symtab.lookup tab1 n of SOME e' => pointer_eq (e, e') | NONE => false) then I
        else Symtab.update (n, e)) tab2 tab0;
  in SEnv {vals = new v1 v2 v0, strs = new s1 s2 s0, typs = new t1 t2 t0} end

and add_datatype prefix (name, cs) env =
  let
    val cons = datatype_cons prefix (name, cs);
    val _ = local_cons := map #2 cons @ ! local_cons;
  in env |> fold (add_val o apsnd ECon) cons |> add_typ (name, cons) end

and replicate_type _ new old env =
  let
    val path = split_path old;
    val cons =
      (case lookup_typ env path of
        SOME cs => cs
      | NONE =>
          (case AList.lookup (op =) prim_typs (List.last path) of
            SOME cs => cs
          | NONE => []));  (*not a datatype, but a type that is given another name in this way*)
  in env |> fold (add_val o apsnd ECon) cons |> add_typ (new, cons) end

(*Structures of the compiler are only known by the names in the tree.*)
and open_str loc vs name env =
  (case lookup_str env (space_explode "." name) of
    SOME s => add_env s env
  | NONE =>
      fold (fn v: value =>
        (case #decl v of
          SOME ("Standard Basis", _, _) => add_val (#name v, prim_ent (name ^ "." ^ #name v) v TBad)
        | _ => raise Error ("unknown structure " ^ name, loc))) vs env)

and datatype_cons prefix (name, cs) : (string * con) list =
  let
    val names = sort_strings (map (fn (v: value, _) => #name v) cs);
    fun is_nullary n = exists (fn (v: value, _) => #name v = n andalso (case #class v of CCon (0, _) => true | _ => false)) cs;
    val (nullary, block) = List.partition is_nullary names;
    val _ =
      (case cs of
        (_, ty) :: _ =>
          (case #2 (strip_fun ty) of
            TCon (_, id, _) => Unsynchronized.change datatypes (Symtab.update (id, (length nullary, length block)))
          | _ => ())
      | _ => ());
    val res =
     cs |> map (fn ({name = n, class, ...}, _) =>
      let val flat = (case class of CCon (k, _) => k | _ => 0) in
        (n, {name = unique (prefix ^ con_ident n), num = find_index (fn m => m = n) (if flat = 0 then nullary else block),
          nullary = flat = 0, flat = flat, nullaries = length nullary, blocks = length block})
      end);
    val _ =
      (case cs of
        (_, ty) :: _ =>
          (case #2 (strip_fun ty) of
            TCon (_, id, _) =>
              let
                (*each constructor has type variables of its own*)
                fun con ((n, c), (_, ty)) =
                  (case ty of
                    TFun (a, TCon (_, _, ts)) =>
                      (n, c, subst_ty (map_index (fn (i, TVar (k, _)) => ("'" ^ string_of_int k, TVar (i, false)) | (i, t) => (full_ty t, t)) ts) a)
                  | _ => (n, c, TRec []));
                val arity = (case #2 (strip_fun ty) of TCon (_, _, ts) => length ts | _ => 0);
              in Unsynchronized.change type_cons (Symtab.update (id, (map (fn i => "'" ^ string_of_int i) (0 upto arity - 1), map con (res ~~ cs)))) end
          | _ => ())
      | _ => ());
  in res end;


(** structures and functors **)

(*where declarations go*)
type place = {fctor: fctor option, prefix: string, items: item list Unsynchronized.ref};

fun add_item ({items, ...}: place) item = items := item :: ! items;

val global_markers = Unsynchronized.ref ([]: marker list);

fun slot_ref (place: place) =
  (case #fctor place of
    SOME (Fctor {slots, ...}) => slots
  | NONE => global_slots);

fun new_slot place = let val r = slot_ref place; val n = ! r in r := n + 1; n end;

fun own_inst (place: place) = Option.map (K IK) (#fctor place);

fun new_top (place: place) name ty loc =
  Top {id = new_id (), name = unique (#prefix place ^ ident name), owner = #fctor place, def = Unsynchronized.ref Undefined, ty = ty, loc = loc};

fun define (Top {def, ...}) d = def := d;

(*A hook for the simplifier.*)
val simplify = Unsynchronized.ref (I: cx -> cx);
val simplify_lam = Unsynchronized.ref (I: lam -> lam);
val eta = Unsynchronized.ref (I: cx -> cx);
val unpack = Unsynchronized.ref (fn _: ty list => fn lam: lam => lam);
val note_function = Unsynchronized.ref (fn _: top => fn _: lam => ());

(*Functions that call C libraries, and functions of sml/runtime that do the same.*)
val natives = [("SHA1.digest_string_external", "PolySHA1Digest"), ("Main.write_state", "PolySaveImage")];
(*Values that are only needed for these calls.*)
val skipped_values = ["SHA1.library_call", "PolyML.Exception.functionCode", "PolyML.Exception.compiledCode"];
(*A function that is made by the code generator of Poly/ML: it raises the exception with a given packet.*)
val native_values = [("PolyML.Exception.raiseFn", "PolyRaisePacket")];

(*The ML compiler: finds the program that was translated from a text. What it does with the program is up to the
  function for results among the parameters.*)
fun compiler_body [P1 get, P1 params] = compiler_body [PN [get, params]]
  | compiler_body [PN [get, params]] =
      let
        val n = new_var "n" RV false;
        val run = {pars = [PN []], body = XPrim ("PolyRunProgram", TBad, [XVar n]), ret = RV, name = "code", loc = no_loc}: lam;
      in XLet (n, XPrim ("PolyReadProgram", TBad, [XVar get]), XPrim ("PolyCompilerResult", TBad, [XVar params, XLam run]), 0) end
  | compiler_body _ = raise Fail "compiler_body";

(*An expression or a function of the source, with everything that is in it.*)
fun reading (l: loc) run new = audit "reading the source" (K (#file l ^ ":" ^ string_of_int (#l1 l))) [] run new;
fun read_exp env e = reading (loc_of e) (fn () => elab env e) single;
fun read_fn env name loc ty ms = reading loc (fn () => elab_fn env name loc ty ms) (fn lam => [XLam lam]);
fun read_fbind env (b: fbind) = reading (#loc b) (fn () => elab_fbind env b) (fn lam => [XLam lam]);

(*The simplifier may expand calls of functions that are complete.*)
fun define_fun place top lam =
  let
    val lam' = ! unpack (#1 (strip_fun (top_ty top))) (! simplify_lam lam);
    val _ =
      if top_name top = "polyCompiler" orelse AList.defined (op =) natives (top_name top)
      then Unsynchronized.change replaced (cons (#loc lam)) else ();
    val lam' =
      if top_name top = "polyCompiler" then
        {pars = #pars lam', body = compiler_body (#pars lam'), ret = #ret lam', name = #name lam', loc = #loc lam'}
      else lam';
    val lam' =
      (case AList.lookup (op =) natives (top_name top) of
        SOME n =>
          let val {pars, ret, name, loc, ...} = lam'
          in {pars = pars, body = XPrim (n, top_ty top, map XVar (pars_vars pars)), ret = ret, name = name, loc = loc} end
      | NONE => lam');
  in ! note_function top lam'; define top (Function lam'); add_item place (IFun top) end;

fun top_ent place top = ETop (top, own_inst place);

(*A value at the top level: a function, another name for something, or a slot that is filled when the file is loaded.*)
fun define_val place name ty loc e env0 env =
  (case strip e of
    Fn (l, fty, ms) =>
      let
        val top = new_top place name ty loc;
        val _ = define_fun place top (read_fn env0 (ident name) l fty ms);
      in add_val (name, top_ent place top) env end
  | _ =>
      let
        val a = ! eta (! simplify (read_exp env0 e));
        fun alias ent = add_val (name, ent) env;
      in
        (case a of
          XTop (t, i) => alias (ETop (t, i))
        | XPrimRef (n, t) => alias (EPrim (n, t))
        | XParam p => alias (EParam p)
        | XLam lam =>
            let
              val top = new_top place name ty loc;
              val _ = define_fun place top lam;
            in alias (top_ent place top) end
        | _ =>
            let
              val top = new_top place name ty loc;
              val _ = define top (Slot (new_slot place));
              val _ =
                if member (op =) skipped_values (top_name top) orelse AList.defined (op =) native_values (top_name top)
                then Unsynchronized.change replaced (cons (loc_of e)) else ();
              val a' =
                if member (op =) skipped_values (top_name top) then XUnit
                else
                  (case AList.lookup (op =) native_values (top_name top) of
                    SOME n => XPrimRef (n, TFun (TVar (0, false), TVar (1, false)))
                  | NONE => a);
              val _ = add_item place (IEval (XSet (top, own_inst place, a'), #l1 loc));
            in alias (top_ent place top) end)
      end);

(*RunCall.addOverload f "op"*)
fun overload_dec place env e =
  (case strip e of
    App (loc, _, _, f, arg) =>
      (case strip f of
        App (loc', _, _, g, h) =>
          (case strip g of
            Id (_, _, TFun (ty, _), {access = "OAddOverload", ...}) => SOME (loc, loc', ty, h, arg)
          | Id (_, n, TFun (ty, _), _) =>
              (case lookup_path env (split_path n) of
                SOME (EPrim ("OAddOverload", _)) => SOME (loc, loc', ty, h, arg)
              | _ => NONE)
          | _ => NONE)
      | _ => NONE)
  | _ => NONE)
  |> (fn NONE => false
      | SOME (loc, loc', ty, h, arg) =>
          (case elab env arg of
            XStr s =>
              let
                val d = ty_desc (arg_ty ty);
                val _ = List.app (note_place followed) [loc, loc'];
                fun install ent =
                  Unsynchronized.change overloads (Symtab.update (s ^ " " ^ d, ent) #> Symtab.update (s ^ " " ^ ty_file d, ent));
                val _ =
                  (case elab env h of
                    XTop (t, i) => install (ETop (t, i))
                  | XPrimRef (n, t) => install (EPrim (n, t))
                  | _ =>
                      if String.isPrefix "conv" s then ()  (*constants are not converted when the program runs*)
                      else (case lookup_path (define_val place s ty loc h env env) [s] of SOME ent => install ent | NONE => ()));
              in true end
          | _ => false));

fun is_id e = (case strip e of Id (_, _, _, {class = CCon _, ...}) => false | Id (_, _, _, {class = CExn _, ...}) => false | Id _ => true | _ => false);

fun top_dec (place: place) d env =
  (case d of
    Val (loc, binds) =>
      if exists #2 binds then
        let
          val fs = binds |> map (fn (l, _, p, e) =>
            (case (strip p, strip e) of
              (Id (_, n, ty, _), Fn (l', ty', ms)) => (n, new_top place n ty l, (l', ty', ms))
            | _ => raise Error ("recursive value", l)));
          val env' = fold (fn (n, t, _) => add_val (n, top_ent place t)) fs env;
          val lams = fs |> map (fn (n, _, (l, ty, ms)) => read_fn env' (ident n) l ty ms);
          val _ = List.app (fn ((_, t, _), lam) => define_fun place t lam) (fs ~~ lams);
        in env' end
      else
        let
          fun bind (l, _, p, e) env' =
            if overload_dec place env e then env' else
            (case strip p of
              Id ({l1 = 0, ...}, "it", _, _) => eval l e env'
            | Id (_, n, ty, {class, ...}) =>
                if (case class of CCon _ => false | CExn _ => false | _ => true) then define_val place n ty l e env env'
                else eval l e env'
            | Unit _ => eval l e env'
            | Wild _ => eval l e env'
            | _ =>
                let
                  val a = read_exp env e;
                  val (q, acc) = elab_pat env p [];
                  (*each variable gets a slot*)
                  val tops = rev acc |> map (fn (n, ent) =>
                    (case ent of
                      EVar v => let val t = new_top place n TBad l in define t (Slot (new_slot place)); (n, t, v) end
                    | _ => raise Error ("pattern", l)));
                  val b = fold_rev (fn (_, t, v) => fn b => XSeq (XSet (t, own_inst place, XVar v), b, #l1 l)) tops XUnit;
                  val _ = add_item place (IEval (! simplify (match_on [a] [{pats = [q], body = b, line = #l1 l}] Bind_Fail l), #l1 l));
                in fold (fn (n, t, _) => add_val (n, top_ent place t)) tops env' end)
          and eval l e env' = (add_item place (IEval (! simplify (read_exp env e), #l1 l)); env');
        in fold bind binds env end
  | Fun (_, binds) =>
      let
        val tops = binds |> map (fn {value, ty, loc, ...} => (#name value, new_top place (#name value) ty loc));
        val env' = fold (fn (n, t) => add_val (n, top_ent place t)) tops env;
        val lams = map (read_fbind env') binds;
        val _ = List.app (fn ((_, t), lam) => define_fun place t lam) (tops ~~ lams);
      in env' end
  | Open (loc, names, vs, ss) => fold (open_str loc vs) names env
  | Local (_, ds1, ds2) =>
      let
        val env1 = fold (top_dec place) ds1 env;
        val env2 = fold (top_dec place) ds2 env1;
      in hide env env1 env2 end
  | Type l => (add_item place (INote l); env)
  | Fix l => (add_item place (INote l); env)
  | Datatype (l, dts) => top_datatypes place l dts env
  | Abstype (l, dts, ds) =>
      let
        val env1 = top_datatypes place l dts env;
        val env2 = fold (top_dec place) ds env1;
      in hide env env1 env2 end
  | Repl (l, new, old) => (add_item place (INote l); replicate_type l new old env)
  | Exn (_, l) =>
      let
        fun bind (l, n, _, ty, NONE) env' =
              let
                val t = new_top place n ty l;
                val _ = define t (Slot (new_slot place));
                val _ = add_item place (IEval (XSet (t, own_inst place, ! simplify (exception_id n ty)), #l1 l));
              in add_val (n, EExn (XTop (t, own_inst place), n, is_fun ty)) env' end
          | bind (l, n, _, _, SOME e) env' = add_val (n, exn_alias env e l) env';
      in fold bind l env end
  | Do e =>
      if overload_dec place env e then env
      else (add_item place (IEval (! simplify (read_exp env e), #l1 (loc_of e))); env))

and top_datatypes place l dts env =
  let
    val conss = map (fn dt => (#1 dt, datatype_cons (#prefix place) dt)) dts;
    val _ = add_item place (IData (l, maps (map #2 o #2) conss));
  in fold (fn (n, cons) => fold (add_val o apsnd ECon) cons #> add_typ (n, cons)) conss env end;


(*The names that a signature lets through. What the compiler has by itself is only known from the signature.*)
fun restrict loc path (Iface {vals, strs}) (SEnv {vals = v, strs = s, typs}) =
  let
    fun prim (vl: value) = (case #decl vl of SOME ("Standard Basis", _, _) => true | _ => false);
    fun value (n, vl: value, ty) tab =
      (case Symtab.lookup v n of
        SOME ent => Symtab.update (n, ent) tab
      | NONE =>
          if n = "true" orelse n = "false" then tab
          else if prim vl then Symtab.update (n, prim_ent (path ^ n) vl ty) tab
          else raise Error ("missing in structure: " ^ path ^ n, loc));
    fun only_prims (Iface {vals, strs}) = forall (prim o #2) vals andalso forall (only_prims o #2) strs;
    fun str (n, i) tab =
      (case Symtab.lookup s n of
        SOME env => Symtab.update (n, restrict loc (path ^ n ^ ".") i env) tab
      | NONE =>
          if only_prims i then Symtab.update (n, restrict loc (path ^ n ^ ".") i empty_env) tab
          else raise Error ("missing in structure: " ^ path ^ n, loc));
  in SEnv {vals = fold value vals Symtab.empty, strs = fold str strs Symtab.empty, typs = typs} end;

(*What a functor knows about its argument.*)
fun formal (Fctor {id, params, slots, name, ...}) prefix iface =
  let
    (*Constructors are numbered by their names, so they are the same as in any argument.*)
    fun result_id ty = (case #2 (strip_fun ty) of TCon (n, d, _) => (n, d) | _ => ("", ""));
    fun datatype_env vals =
      let
        val cons = vals |> map_filter (fn (_, v: value, ty) => (case #class v of CCon _ => SOME (result_id ty, (v, ty)) | _ => NONE));
      in AList.group (op =) cons |> map (fn ((n, _), cs) =>
        let val cons = datatype_cons (name ^ ".") ("", cs) in local_cons := map #2 cons @ ! local_cons; (n, cons) end) end;
    fun new_param path n ty exn =
      let
        val slot = ! slots;
        val _ = slots := slot + 1;
        val p = Param {fctor = id, name = ident (String.translate (fn #"." => "_" | c => String.str c) path), path = path, ty = ty, slot = slot, exn = exn};
        val _ = params := p :: ! params;
      in p end;
    fun formal_env prefix (Iface {vals, strs}) =
      let
        val typs = datatype_env vals;
        val cons = maps #2 typs;
        fun value (n, v: value, ty) tab =
          (case #class v of
            CCon _ => Symtab.update (n, ECon (the (AList.lookup (op =) cons n))) tab
          | CExn _ => Symtab.update (n, EExn (XParam (new_param (prefix ^ n) n ty true), n, is_fun ty)) tab
          | _ => Symtab.update (n, EParam (new_param (prefix ^ n) n ty false)) tab);
        fun str (n, i) tab = Symtab.update (n, formal_env (prefix ^ n ^ ".") i) tab;
      in SEnv {vals = fold value vals Symtab.empty, strs = fold str strs Symtab.empty, typs = Symtab.make typs} end;
  in formal_env prefix iface end;


type state = {env: senv, fctors: fctor Symtab.table};

(*What two values say about a type, taken together: NONE leaves open what SOME would hold.*)
fun join_ty (a, b) =
  (case (a, b) of
    (TVar _, _) => b
  | (TBad, _) => b
  | (TCon (n, d, ts), TCon (_, d', ts')) => if d = d' andalso length ts = length ts' then TCon (n, d, map join_ty (ts ~~ ts')) else a
  | (TFun (a1, a2), TFun (b1, b2)) => TFun (join_ty (a1, b1), join_ty (a2, b2))
  | (TRec fs, TRec fs') => if map #1 fs = map #1 fs' then TRec (map2 (fn (l, t) => fn (_, t') => (l, join_ty (t, t'))) fs fs') else a
  | _ => a);

(*What the types of an argument's signature stand for.*)
fun match_ty (a, b) =
  let fun note d = AList.map_default (op =) (d, b) (fn a => join_ty (a, b)) in
  (case (a, b) of
    (TCon (_, d, ts), TCon (_, d', ts')) =>
      if d = d' andalso length ts = length ts' then fold match_ty (ts ~~ ts')
      else if null ts then note d else I
  | (TCon (_, _, _ :: _), _) => I
  | (TCon (_, _, []), TVar _) => I
  | (TCon (_, _, []), TBad) => I
  | (TCon (_, d, []), _) => note d
  | (TFun (a, b), TFun (a', b')) => match_ty (a, a') #> match_ty (b, b')
  | (TRec fs, TRec fs') => fold (fn (l, t) => (case AList.lookup (op =) fs' l of SOME t' => match_ty (t, t') | NONE => I)) fs
  | _ => I)
  end;

fun match_iface (Iface {vals, strs}) (SEnv {vals = vs, strs = ss, ...}) =
  fold (fn (n, _, ty) =>
    (case Symtab.lookup vs n of
      SOME (ETop (t, _)) => match_ty (ty, top_ty t)
    | SOME (EPrim (_, t)) => match_ty (ty, t)
    | SOME (EParam (Param {ty = t, ...})) => match_ty (ty, t)
    | _ => I)) vals #>
  fold (fn (n, i) => (case Symtab.lookup ss n of SOME env => match_iface i env | NONE => I)) strs;

(*Types of a signature that no datatype declares.*)
fun iface_types (Iface {vals, strs}) =
  let
    fun known d = Symtab.defined (! type_cons) d orelse not (exists_string (fn c => c = "@") d);
    fun go ty =
      (case ty of
        TCon (_, d, ts) => (if known d then I else insert (op =) d) #> fold go ts
      | TFun (a, b) => go a #> go b
      | TRec fs => fold (go o #2) fs
      | _ => I);
  in fold (go o #3) vals #> fold (iface_types o #2) strs end;

fun sub_place (place: place) name : place = {fctor = #fctor place, prefix = #prefix place ^ name ^ ".", items = #items place};

fun str_dec fctors (place: place) d env =
  (case d of
    Core d => top_dec place d env
  | SLocal (_, ds1, ds2) =>
      let
        val env1 = fold (str_dec fctors place) ds1 env;
        val env2 = fold (str_dec fctors place) ds2 env1;
      in hide env env1 env2 end
  | Structure (_, binds) =>
      let
        fun bind {loc, name, iface, str} env' =
          let
            (*a structure that only the compiler knows*)
            val path = (case str of Sid (_, n) => if is_none (lookup_str env (space_explode "." n)) then n ^ "." else name ^ "." | _ => name ^ ".");
            val s = str_exp fctors (sub_place place (ident name)) (SOME name) str env
          
          in add_str (name, restrict loc path iface s) env' end;
      in fold bind binds env end)

(*Answers the environment of the structure itself.*)
and str_exp fctors place name str env =
  (case str of
    Sid (l, n) =>
      (case lookup_str env (space_explode "." n) of
        SOME s => s
      | NONE => empty_env)
  | Struct (_, ds) =>
      fold (str_dec fctors place) ds env  (*the names of the structure are picked by its interface*)
  | Scon (_, _, s) => str_exp fctors place name s env
  | Fapp (l, n, arg_iface, res_iface, arg) =>
      let
        val f as Fctor {env = fenv, slots, codes, markers, params, ...} =
          (case Symtab.lookup fctors n of SOME f => f | NONE => raise Error ("unknown functor " ^ n, l));
        val s = str_exp fctors place NONE arg env;
        val marker = Marker {id = new_id (), name = unique (String.substring (#prefix place, 0, size (#prefix place) - 1)),
          fctor = f, owner = #fctor place, arg = Unsynchronized.ref (restrict l "" arg_iface s),
          slots = Unsynchronized.ref 0, codes = Unsynchronized.ref 0};
        val _ = (case #fctor place of SOME (Fctor {markers = ms, ...}) => ms := marker :: ! ms | NONE => global_markers := marker :: ! global_markers);
        val _ = Unsynchronized.change marker_types (Inttab.update (marker_id marker, match_iface arg_iface s []));
        val inst = IM (marker, own_inst place);
        val _ = add_item place (IInst (marker, own_inst place, l));
      in restrict l "" res_iface (view_env inst (! fenv)) end);

(* files *)

fun file_name f =
  let
    (*locations of Isabelle have properties in a markup*)
    fun props s = (case first_field "\^Ffile=" s of NONE => NONE | SOME (_, rest) => SOME (hd (String.tokens (fn c => c = #"\^E" orelse c = #"\^F") rest)));
  in the_default f (props f) end;

fun top_program (place: place) d ({env, fctors}: state) : state =
  (case d of
    (*ml_compiler0.ML gives three functions of the compiler other names in this way*)
    Str (Core (Open ({l1 = 0, ...}, ["PolyML", "RunCall"], _, _))) =>
      let
        val prims = [("ML_system_pretty", "OGetPretty"), ("ML_system_pp", "OAddPretty"), ("ML_system_overload", "OAddOverload")];
      in {env = fold (fn (n, p) => add_val (n, EPrim (p, TBad))) prims env, fctors = fctors} end
  | Str d => {env = str_dec fctors place d env, fctors = fctors}
  | Signature (l, _) => (add_item place (INote l); {env = env, fctors = fctors})
  | Functor (_, binds) =>
      let
        fun bind {loc, name, arg, arg_iface, res_iface, body} ({env = env', fctors}: state) : state =
          let
            val f as Fctor {env = fenv, params, ...} =
              Fctor {id = new_id (), name = unique (ident name), params = Unsynchronized.ref [], env = Unsynchronized.ref empty_env,
                slots = Unsynchronized.ref 0, codes = Unsynchronized.ref 0, markers = Unsynchronized.ref []};
            val _ = Unsynchronized.change formal_types (Inttab.update (fctor_id f, iface_types arg_iface []));
            val s = formal f "" arg_iface;
            val _ = current_functor := SOME f;
            val env1 = if arg = "" then add_env s env else add_str (arg, s) env;
            val items = Unsynchronized.ref [];
            val place' = {fctor = SOME f, prefix = ident name ^ ".", items = items};
            val r = str_exp fctors place' (SOME name) body env1;
            val _ = current_functor := NONE;
            val _ = params := rev (! params);
            val _ = fenv := restrict loc "" res_iface r;
            val _ = add_item place (IFctor (f, rev (! items), loc));
          in {env = env', fctors = Symtab.update (name, f) fctors} end;
      in fold bind binds {env = env, fctors = fctors} end);

end;

end;
