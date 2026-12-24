(*  Title:      core.ML

The language between ML and Blood: names are resolved, patterns and functions still have the shape they have in ML.
*)

structure Core =
struct

(* how a value is passed around in Blood: as a V, a bool, or not at all *)

datatype rep = RV | RB | RU;

type var = {id: int, name: string, rep: rep, imm: bool};  (*imm: never a reference to the heap*)

(*Constructors without argument and those with one are numbered separately.*)
type con =
 {name: string,        (*in Blood*)
  num: int,
  nullary: bool,
  flat: int,           (*number of fields*)
  nullaries: int,      (*constructors of this datatype without argument*)
  blocks: int};        (*and with one*)

(*Parameters of a function, one for each curried argument. A tuple is taken apart.*)
datatype par = P1 of var | PN of var list;

datatype failure = Match_Fail | Bind_Fail | Reraise;

datatype pat =
  PWild
| PVar of var
| PAs of var * pat
| PCon of con * pat list * var option     (*var: the argument as a tuple*)
| PTuple of pat list
| PInt of int
| PChr of int
| PWord of int
| PLarge of int
| PStr of string
| PBool of bool
| PExn of cx * string * pat option
| PRef of pat

and cx =
  XVar of var
| XTop of top * inst option
| XParam of param
| XInt of int
| XChr of int
| XWord of int
| XLarge of int                            (*64 bits, boxed*)
| XReal of string
| XStr of string
| XBool of bool
| XUnit
| XCon0 of con
| XCon of con * cx list
| XTuple of cx list
| XList of cx list
| XSel of int * cx
| XApp of cx * cx list
| XLam of lam
| XLet of var * cx * cx * int              (*line*)
| XFix of (var * lam) list * cx * int
| XIf of cx * cx * cx * int
| XMatch of cx list * clause list * failure * Dump.loc
| XRaise of cx * Dump.loc
| XHandle of cx * var * cx
| XWhile of cx * cx
| XSeq of cx * cx * int
| XPrim of string * Dump.ty * cx list      (*saturated*)
| XPrimRef of string * Dump.ty             (*as a value*)
| XExnId of string                         (*a new exception*)
| XExn of cx * string * cx                 (*an exception that has not been raised: identity, name, argument*)
| XSet of top * inst option * cx           (*gives a value at the top level its value*)
(*after lifting*)
| XCall of code * inst option * cx list    (*with the values of its free variables and all parameters*)
| XFun of code * inst option * int * cx list    (*a closure that has some of the curried arguments*)
| XArg of param * cx list                  (*a call of a functor's argument*)
| XIs of cx * code * inst option * int     (*whether a function is this one with so many arguments*)
| XWaits of cx * int                       (*whether a function with so many more arguments does nothing but answer a function*)

(*A function without free variables: those that it had come first among the parameters.*)
and code = Code of
 {id: int, name: string, owner: fctor option, env: var list, pars: par list, ret: rep, body: cx Unsynchronized.ref,
  ty: Dump.ty, loc: Dump.loc}

(*a value or function at the top level of a file, a structure or a functor*)
and top = Top of
 {id: int, name: string, owner: fctor option, def: def Unsynchronized.ref, ty: Dump.ty, loc: Dump.loc}
and def =
  Undefined
| Function of lam
| Slot of int                              (*number among the values of its owner*)

(*an instance of a functor: K is the one that generic code is compiled for*)
and inst = IK | IM of marker * inst option
and marker = Marker of
 {id: int, name: string, fctor: fctor, owner: fctor option, arg: senv Unsynchronized.ref,
  slots: int Unsynchronized.ref, codes: int Unsynchronized.ref}    (*offsets in the owner*)
and fctor = Fctor of
 {id: int, name: string, params: param list Unsynchronized.ref, env: senv Unsynchronized.ref,
  slots: int Unsynchronized.ref, codes: int Unsynchronized.ref, markers: marker list Unsynchronized.ref}

and param = Param of {fctor: int, name: string, path: string, ty: Dump.ty, slot: int, exn: bool}  (*exn: the identity of an exception*)

(*what a name stands for*)
and ent =
  EVar of var
| ETop of top * inst option
| EParam of param
| ECon of con
| EExn of cx * string * bool               (*identity, name, whether it has an argument*)
| EPrim of string * Dump.ty
| EId of cx                                (*the identity of an exception*)

and senv = SEnv of
 {vals: ent Symtab.table, strs: senv Symtab.table,
  typs: (string * con) list Symtab.table}    (*datatypes with their constructors*)

withtype lam = {pars: par list, body: cx, ret: rep, name: string, loc: Dump.loc}
and clause = {pats: pat list, body: cx, line: int};


(* names and numbers *)

val counter = Unsynchronized.ref 0;
fun new_id () = Unsynchronized.inc counter;

fun new_var name rep imm : var = {id = new_id (), name = name, rep = rep, imm = imm};
fun eq_var (v: var, w: var) = #id v = #id w;

fun pars_vars pars = maps (fn P1 v => [v] | PN vs => vs) pars;
fun par_size (P1 _) = 1 | par_size (PN vs) = length vs;

fun top_id (Top {id, ...}) = id;
fun top_name (Top {name, ...}) = name;
fun top_def (Top {def, ...}) = ! def;
fun top_ty (Top {ty, ...}) = ty;
fun top_loc (Top {loc, ...}) = loc;
fun top_owner (Top {owner, ...}) = owner;

fun code_id (Code {id, ...}) = id;
fun code_name (Code {name, ...}) = name;
fun code_owner (Code {owner, ...}) = owner;
fun code_body (Code {body, ...}) = ! body;
fun code_pars (Code {pars, ...}) = pars;
fun code_env (Code {env, ...}) = env;
fun code_ret (Code {ret, ...}) = ret;
fun code_loc (Code {loc, ...}) = loc;
fun code_params (Code {env, pars, ...}) = env @ pars_vars pars;

fun fctor_id (Fctor {id, ...}) = id;
fun eq_fctor (f, g) = fctor_id f = fctor_id g;
fun fctor_name (Fctor {name, ...}) = name;
fun fctor_params (Fctor {params, ...}) = ! params;
fun marker_name (Marker {name, ...}) = name;
fun marker_id (Marker {id, ...}) = id;
fun marker_fctor (Marker {fctor, ...}) = fctor;

val empty_env = SEnv {vals = Symtab.empty, strs = Symtab.empty, typs = Symtab.empty};


exception Error of string * Dump.loc;
val no_loc: Dump.loc = {file = "", l1 = 0, p1 = 0, l2 = 0, p2 = 0};


(* types *)

local open Dump in

(*datatypes: how many constructors without and with an argument*)
val datatypes = Unsynchronized.ref (Symtab.empty: (int * int) Symtab.table);

fun is_unit (TRec []) = true | is_unit _ = false;

fun rep_of ty =
  (case ty of
    TCon (_, "bool", _) => RB
  | TRec [] => RU
  | _ => RV);

(*values of this type are equal when they are the same word*)
fun imm_ty ty =
  (case ty of
    TCon (_, d, _) =>
      member (op =) ["char", "word", "FixedInt.int", "bool"] d orelse
        (case Symtab.lookup (! datatypes) d of SOME (_, 0) => true | _ => false)
  | TRec [] => true
  | _ => false);

(*Values of this type are never references. The library of ML has vectors as words while it fills them, so a word can be one.*)
fun no_ref ty = (case ty of TCon (_, "word", _) => false | _ => imm_ty ty);

(*The number of fields of a function's argument: 1 unless the type is a tuple, record or unit.*)
fun ty_size (TRec fs) = length fs
  | ty_size _ = 1;

fun strip_fun (TFun (a, r)) = let val (l, r') = strip_fun r in (a :: l, r') end
  | strip_fun r = ([], r);

fun label_ord (a, b) = prod_ord int_ord string_ord ((size a, a), (size b, b));

(*A name for a whole type.*)
fun full_ty ty =
  (case ty of
    TVar (n, _) => "'" ^ string_of_int n
  | TCon (_, d, []) => d
  | TCon (_, d, ts) => d ^ "(" ^ commas (map full_ty ts) ^ ")"
  | TFun (a, b) => "(" ^ full_ty a ^ "->" ^ full_ty b ^ ")"
  | TRec fs => "{" ^ commas (map (fn (l, t) => l ^ ":" ^ full_ty t) fs) ^ "}"
  | TOver l => Dump.default_type l
  | TBad => "bad");

(*A type is known by its name and the place of its declaration. Inside of a functor the name can have the argument in front.*)
fun type_place d =
  (case first_field "@" d of
    SOME (n, place) => List.last (space_explode "." n) ^ "@" ^ place
  | NONE => d);

fun subst_ty env ty =
  (case ty of
    TVar (n, _) => the_default ty (AList.lookup (op =) env ("'" ^ string_of_int n))
  | TCon (n, d, ts) => (case AList.lookup (op =) env (type_place d) of SOME t => t | NONE => TCon (n, d, map (subst_ty env) ts))
  | TFun (a, b) => TFun (subst_ty env a, subst_ty env b)
  | TRec fs => TRec (map (apsnd (subst_ty env)) fs)
  | _ => ty);

fun exists_con p ty =
  (case ty of
    TCon (_, d, ts) => p d orelse exists (exists_con p) ts
  | TFun (a, b) => exists_con p a orelse exists_con p b
  | TRec fs => exists (exists_con p o #2) fs
  | _ => false);

end;


(* types that a functor only knows by the signature of its argument *)

(*functor: descriptions of these types; instance: what they stand for*)
val formal_types = Unsynchronized.ref (Inttab.empty: string list Inttab.table);
val marker_types = Unsynchronized.ref (Inttab.empty: (string * Dump.ty) list Inttab.table);

fun is_formal_type f ty = exists_con (member (op =) (Inttab.lookup_list (! formal_types) (fctor_id f)) o type_place) ty;

(*A type as one more argument of a functor, for what is printed by type.*)
fun type_param (Fctor {id, params, ...}) ty =
  let val path = "type " ^ full_ty ty in
    (case find_first (fn Param {path = p, ...} => p = path) (! params) of
      SOME p => p
    | NONE =>
        let
          val p = Param {fctor = id, name = "type_" ^ string_of_int (length (! params)), path = path,
            ty = Dump.TCon ("type", "type", [ty]), slot = 0, exn = false};
          val _ = params := ! params @ [p];
        in p end)
  end;


(* patterns *)

fun pat_vars p =
  (case p of
    PVar v => [v]
  | PAs (v, p) => v :: pat_vars p
  | PCon (_, ps, v) => the_list v @ maps pat_vars ps
  | PTuple ps => maps pat_vars ps
  | PExn (_, _, SOME p) => pat_vars p
  | PRef p => pat_vars p
  | _ => []);

fun irrefutable p =
  (case p of
    PWild => true
  | PVar _ => true
  | PAs (_, p) => irrefutable p
  | PCon ({nullaries, blocks, ...}, ps, _) => nullaries + blocks = 1 andalso forall irrefutable ps
  | PTuple ps => forall irrefutable ps
  | PRef p => irrefutable p
  | _ => false);


(*Whether a pattern looks into a reference.*)
fun reads_ref p =
  (case p of
    PRef _ => true
  | PAs (_, p) => reads_ref p
  | PCon (_, ps, _) => exists reads_ref ps
  | PTuple ps => exists reads_ref ps
  | PExn (_, _, SOME p) => reads_ref p
  | _ => false);

(*Whether some row matches every value.*)
fun exhaustive rows =
  let
    fun strip (PAs (_, p)) = strip p
      | strip (PVar _) = PWild
      | strip p = p;
    fun wilds n = replicate n PWild;
    fun go [] = false
      | go ([] :: _) = true
      | go rows =
          let
            val rows = map (fn p :: ps => (strip p, ps) | [] => raise Match) rows;
            fun default () = go (map_filter (fn (PWild, ps) => SOME ps | _ => NONE) rows);
            fun special n f = go (map_filter (fn (PWild, ps) => SOME (wilds n @ ps) | (p, ps) => Option.map (fn qs => qs @ ps) (f p)) rows);
          in
            (case get_first (fn (PWild, _) => NONE | (p, _) => SOME p) rows of
              NONE => default ()
            | SOME (PTuple ps) => special (length ps) (fn PTuple qs => SOME qs | _ => NONE)
            | SOME (PRef _) => special 1 (fn PRef q => SOME [q] | _ => NONE)
            | SOME (PBool _) =>
                if exists (fn (PBool true, _) => true | _ => false) rows andalso exists (fn (PBool false, _) => true | _ => false) rows
                then special 0 (fn PBool true => SOME [] | _ => NONE) andalso special 0 (fn PBool false => SOME [] | _ => NONE)
                else default ()
            | SOME (PCon ({nullaries, blocks, ...}, _, _)) =>
                let
                  val cons = distinct (fn ((a, b, _), (c, d, _)) => a = c andalso b = d)
                    (map_filter (fn (PCon (c, ps, _), _) => SOME (#nullary c, #num c, length ps) | _ => NONE) rows);
                in
                  if length cons = nullaries + blocks then
                    cons |> forall (fn (nullary, num, n) =>
                      special n (fn PCon (c, qs, _) => if #nullary c = nullary andalso #num c = num then SOME qs else NONE | _ => NONE))
                  else default ()
                end
            | SOME _ => default ())
          end;
  in go rows end;


(* traversal *)

fun map_pat_cx f p =
  (case p of
    PAs (v, p) => PAs (v, map_pat_cx f p)
  | PCon (c, ps, v) => PCon (c, map (map_pat_cx f) ps, v)
  | PTuple ps => PTuple (map (map_pat_cx f) ps)
  | PExn (e, n, p) => PExn (f e, n, Option.map (map_pat_cx f) p)
  | PRef p => PRef (map_pat_cx f p)
  | _ => p);

fun fold_pat_cx f p =
  (case p of
    PAs (_, p) => fold_pat_cx f p
  | PCon (_, ps, _) => fold (fold_pat_cx f) ps
  | PTuple ps => fold (fold_pat_cx f) ps
  | PExn (e, _, p) => f e #> (case p of SOME p => fold_pat_cx f p | NONE => I)
  | PRef p => fold_pat_cx f p
  | _ => I);

(*Applies f to the direct parts of an expression.*)
fun map_cx f e =
  (case e of
    XCon (c, es) => XCon (c, map f es)
  | XTuple es => XTuple (map f es)
  | XList es => XList (map f es)
  | XSel (i, e) => XSel (i, f e)
  | XApp (e, es) => let val e = f e in XApp (e, map f es) end
  | XLam lam => XLam (map_lam f lam)
  | XLet (v, a, b, l) => let val a = f a in XLet (v, a, f b, l) end
  | XFix (fs, b, l) => let val fs = map (apsnd (map_lam f)) fs in XFix (fs, f b, l) end
  | XIf (a, b, c, l) => let val a = f a; val b = f b in XIf (a, b, f c, l) end
  | XMatch (es, cs, k, l) =>
      let val es = map f es
      in XMatch (es, map (fn {pats, body, line} => {pats = map (map_pat_cx f) pats, body = f body, line = line}) cs, k, l) end
  | XRaise (e, l) => XRaise (f e, l)
  | XHandle (a, v, b) => let val a = f a in XHandle (a, v, f b) end
  | XWhile (a, b) => let val a = f a in XWhile (a, f b) end
  | XSeq (a, b, l) => let val a = f a in XSeq (a, f b, l) end
  | XPrim (n, t, es) => XPrim (n, t, map f es)
  | XExn (i, n, e) => let val i = f i in XExn (i, n, f e) end
  | XSet (t, i, e) => XSet (t, i, f e)
  | XCall (c, i, es) => XCall (c, i, map f es)
  | XFun (c, i, k, es) => XFun (c, i, k, map f es)
  | XArg (p, es) => XArg (p, map f es)
  | XIs (e, c, i, k) => XIs (f e, c, i, k)
  | XWaits (e, m) => XWaits (f e, m)
  | _ => e)
and map_lam f ({pars, body, ret, name, loc}: lam) : lam = {pars = pars, body = f body, ret = ret, name = name, loc = loc};

fun fold_cx f e =
  (case e of
    XCon (_, es) => fold f es
  | XTuple es => fold f es
  | XList es => fold f es
  | XSel (_, e) => f e
  | XApp (e, es) => f e #> fold f es
  | XLam {body, ...} => f body
  | XLet (_, a, b, _) => f a #> f b
  | XFix (fs, b, _) => fold (fn (_, {body, ...}) => f body) fs #> f b
  | XIf (a, b, c, _) => f a #> f b #> f c
  | XMatch (es, cs, _, _) => fold f es #> fold (fn {pats, body, ...} => fold (fold_pat_cx f) pats #> f body) cs
  | XRaise (e, _) => f e
  | XHandle (a, _, b) => f a #> f b
  | XWhile (a, b) => f a #> f b
  | XSeq (a, b, _) => f a #> f b
  | XPrim (_, _, es) => fold f es
  | XExn (i, _, e) => f i #> f e
  | XSet (_, _, e) => f e
  | XCall (_, _, es) => fold f es
  | XFun (_, _, _, es) => fold f es
  | XArg (_, es) => fold f es
  | XIs (e, _, _, _) => f e
  | XWaits (e, _) => f e
  | _ => I);


(* books *)

(*Each step of the translation has to account for every name that it was given: of functions and values, of primitives, of parameters
  of functors. The same goes for arguments of calls, exceptions, handlers, loops, settings, and constants and constructors in patterns.
  What a step leaves out or puts in on purpose it notes; everything else must still be there after it.*)

(*names of functions and values at the top level have their own number, everything else gets one below 0*)
val numbers = Unsynchronized.ref (Symtab.empty: int Symtab.table);
fun number_of s =
  (case Symtab.lookup (! numbers) s of
    SOME n => n
  | NONE => let val n = ~ 1 - Symtab.size (! numbers) in (Unsynchronized.change numbers (Symtab.update (s, n)); n) end);

val argument = number_of "argument of a call";
val [raising, handling, looping, setting, new_exception, testing] =
  map number_of ["raise", "handle", "while", "setting of a value", "new exception", "constant or constructor in a pattern"];

(*How many constants, and constructors that are not the only one of their type, a pattern asks for.*)
fun tests p =
  (case p of
    PWild => 0
  | PVar _ => 0
  | PAs (_, p) => tests p
  | PCon ({nullaries, blocks, ...}, ps, _) => (if nullaries + blocks > 1 then 1 else 0) + Integer.sum (map tests ps)
  | PTuple ps => Integer.sum (map tests ps)
  | PExn (_, _, p) => 1 + (case p of SOME p => tests p | NONE => 0)
  | PRef p => tests p
  | _ => 1);

(*Functions that are made for primitives that are used as values.*)
val made_for = Unsynchronized.ref (Inttab.empty: int Inttab.table);
fun code_number c = (case Inttab.lookup (! made_for) (code_id c) of SOME n => n | NONE => code_id c);

(*env: what variables will be replaced by*)
fun names_in env e =
  let
    fun add n k = Inttab.map_default (n, 0) (fn m => m + k);
    fun param (Param {fctor, path, ...}) = number_of ("parameter " ^ string_of_int fctor ^ " " ^ path);
    fun go e =
      (case e of
        XVar v => (case Inttab.lookup env (#id v) of SOME e => names_in Inttab.empty e | NONE => I)
      | XTop (t, _) => add (top_id t) 1
      | XParam p => add (param p) 1
      | XArg (p, _) => add (param p) 1
      | XPrim (n, _, _) => add (number_of n) 1
      | XPrimRef (n, _) => add (number_of n) 1
      | XCall (c, _, _) => add (code_number c) 1
      | XFun (c, _, _, _) => add (code_number c) 1
      | XApp (_, es) => add argument (length es)
      | XRaise _ => add raising 1
      | XHandle _ => add handling 1
      | XWhile _ => add looping 1
      | XSet _ => add setting 1
      | XExnId _ => add new_exception 1
      | XMatch (_, cs, _, _) => (case Integer.sum (maps (map tests o #pats) cs) of 0 => I | n => add testing n)
      | _ => I) #> fold_cx go e;
  in go e end;
val names = names_in Inttab.empty;

(*What has to be there in addition to what was there before the step, or less.*)
val booked = Unsynchronized.ref (Inttab.empty: int Inttab.table);
fun book sign tab = Unsynchronized.change booked (Inttab.fold (fn (n, k) => Inttab.map_default (n, 0) (fn m => m + sign * k)) tab);
fun comes e = book 1 (names e Inttab.empty);
fun goes e = book ~1 (names e Inttab.empty);
fun goes_in env e = book ~1 (names_in env e Inttab.empty);
fun goes_arguments n = book ~1 (Inttab.make [(argument, n)]);
fun comes_one n = book 1 (Inttab.make [(n, 1)]);
fun comes_tests p = (case tests p of 0 => () | n => book 1 (Inttab.make [(testing, n)]));

(*applications of the source that were read, by their places, and those that are for the translator itself*)
val seen = Unsynchronized.ref (Symtab.empty: Symtab.set);
val followed = Unsynchronized.ref (Symtab.empty: Symtab.set);
fun place_key ({file, l1, p1, p2, ...}: Dump.loc) = file ^ " " ^ string_of_int l1 ^ " " ^ string_of_int p1 ^ " " ^ string_of_int p2;
fun note_place tab l = Unsynchronized.change tab (Symtab.update (place_key l, ()));

(*steps: how many there were and how many names they had to keep*)
val steps = Unsynchronized.ref (Symtab.empty: (int * int) Symtab.table);
val losses = Unsynchronized.ref ([]: string list);

fun audit step where_ old run new =
  let
    val outer = ! booked;
    val _ = booked := Inttab.empty;
    val res = run ();
    val due = fold names old (! booked);
    val _ = booked := outer;
    val there = fold names (new res) Inttab.empty;
    fun check (n, k) total =
      if k <= 0 then total
      else
       (if the_default 0 (Inttab.lookup there n) >= k then ()
        else
          let
            fun name (XTop (t, _)) = if top_id t = n then insert (op =) (top_name t) else I
              | name e = fold_cx name e;
            val what = (case Symtab.fold (fn (s, m) => if m = n then cons s else I) (! numbers) (fold name old []) of s :: _ => s | [] => string_of_int n);
          in
            Unsynchronized.change losses (cons (step ^ ", " ^ where_ res ^ ": " ^ what ^ " is there " ^
              string_of_int (the_default 0 (Inttab.lookup there n)) ^ " times and should be " ^ string_of_int k ^ " times"))
          end;
        total + k);
    val total = Inttab.fold check due 0;
    val _ = Unsynchronized.change steps (Symtab.map_default (step, (0, 0)) (fn (i, j) => (i + 1, j + total)));
  in res end;

(*Parts that a step leaves out on purpose, with the reason.*)
val dropped = Unsynchronized.ref ([]: (string * cx) list);
fun drop_part reason e =
  let
    exception Yes;
    fun go e () = (case e of XRaise _ => raise Yes | XHandle _ => raise Yes | XStr _ => raise Yes | _ => fold_cx go e ());
    val _ = goes e;
  in (go e () handle Yes => Unsynchronized.change dropped (cons (reason, e))) end;

(*A value that is left out because nobody needs it: nothing in it may be a call, or able to fail or to change something.*)
fun drop_value reason e =
  let
    fun harmless e =
      (case e of
        XVar _ => true | XTop _ => true | XParam _ => true | XInt _ => true | XChr _ => true | XWord _ => true | XLarge _ => true
      | XReal _ => true | XStr _ => true | XBool _ => true | XUnit => true | XCon0 _ => true | XPrimRef _ => true | XLam _ => true
      | XCon (_, es) => forall harmless es
      | XTuple es => forall harmless es
      | XList es => forall harmless es
      | XSel (_, e) => harmless e
      | XExn (i, _, e) => harmless i andalso harmless e
      | XFun (_, _, _, es) => forall harmless es
      | _ => false);
    fun name e = (case e of XTop (t, _) => cons (top_name t) | XPrim (n, _, _) => cons n | XCall (c, _, _) => cons (code_name c) | _ => I) #> fold_cx name e;
  in
    if harmless e then ()
    else Unsynchronized.change losses (cons (reason ^ ", but it can have an effect: " ^ commas (rev (name e []))));
    drop_part reason e
  end;

fun size_cx e = fold_cx (fn e => fn n => n + size_cx e) e 1;

(*Gives new numbers to everything that is bound.*)
fun rename_var tab (v: var) = (case Inttab.lookup tab (#id v) of SOME w => w | NONE => v);
(*where the handlers are in the source, by their variables*)
val handler_places = Unsynchronized.ref (Inttab.empty: Dump.loc Inttab.table);
(*definitions that the runtime has instead of the source*)
val replaced = Unsynchronized.ref ([]: Dump.loc list);
fun fresh (v: var) tab =
  let
    val w = {id = new_id (), name = #name v, rep = #rep v, imm = #imm v};
    val _ = (case Inttab.lookup (! handler_places) (#id v) of SOME l => Unsynchronized.change handler_places (Inttab.update (#id w, l)) | NONE => ());
  in (w, Inttab.update (#id v, w) tab) end;
fun fresh_list vs tab = fold_map fresh vs tab;

fun rename_pat tab p =
  (case p of
    PVar v => PVar (rename_var tab v)
  | PAs (v, p) => PAs (rename_var tab v, rename_pat tab p)
  | PCon (c, ps, v) => PCon (c, map (rename_pat tab) ps, Option.map (rename_var tab) v)
  | PTuple ps => PTuple (map (rename_pat tab) ps)
  | PExn (e, n, p) => PExn (rename tab e, n, Option.map (rename_pat tab) p)
  | PRef p => PRef (rename_pat tab p)
  | _ => p)

and rename tab e =
  (case e of
    XVar v => XVar (rename_var tab v)
  | XLam lam => XLam (rename_lam tab lam)
  | XLet (v, a, b, l) => let val a = rename tab a; val (w, tab') = fresh v tab in XLet (w, a, rename tab' b, l) end
  | XFix (fs, b, l) =>
      let val (ws, tab') = fresh_list (map #1 fs) tab
      in XFix (ws ~~ map (rename_lam tab' o #2) fs, rename tab' b, l) end
  | XMatch (es, cs, k, l) =>
      let
        val es = map (rename tab) es;
        fun clause {pats, body, line} =
          let val tab' = #2 (fresh_list (maps pat_vars pats) tab)
          in {pats = map (rename_pat tab') pats, body = rename tab' body, line = line} end;
      in XMatch (es, map clause cs, k, l) end
  | XHandle (a, v, b) => let val a = rename tab a; val (w, tab') = fresh v tab in XHandle (a, w, rename tab' b) end
  | _ => map_cx (rename tab) e)

and rename_lam tab ({pars, body, ret, name, loc}: lam) : lam =
  let
    fun par (P1 v) tab = let val (w, tab) = fresh v tab in (P1 w, tab) end
      | par (PN vs) tab = let val (ws, tab) = fresh_list vs tab in (PN ws, tab) end;
    val (pars', tab') = fold_map par pars tab;
  in {pars = pars', body = rename tab' body, ret = ret, name = name, loc = loc} end;


(* instances of functors: from the view of the functor to that of a user of the instance *)

fun lookup_path (SEnv {vals, strs, ...}) path =
  (case path of
    [] => NONE
  | [a] => Symtab.lookup vals a
  | a :: rest => (case Symtab.lookup strs a of SOME env => lookup_path env rest | NONE => NONE));

fun view_inst NONE i = i
  | view_inst (SOME i) IK = i
  | view_inst inst (IM (m, NONE)) = IM (m, NONE)
  | view_inst inst (IM (m, SOME j)) = IM (m, SOME (view_inst inst j));

exception No_Param of string;

(*The entity that a functor's parameter stands for in an instance.*)
fun param_ent inst (Param {path, exn, ty, ...}) =
  (case (inst, ty) of
    (IK, _) => raise No_Param path
  | (IM (Marker {id, owner = f, ...}, owner), Dump.TCon ("type", _, [ty])) =>
      let val ty' = subst_ty (Inttab.lookup_list (! marker_types) id) ty in
        (case f of
          SOME g => if is_formal_type g ty' then view_ent owner (EParam (type_param g ty')) else EId (XPrim ("TypeNumber", ty', []))
        | NONE => EId (XPrim ("TypeNumber", ty', [])))
      end
  | (IM (Marker {arg, name, ...}, owner), _) =>
      (case lookup_path (! arg) (space_explode "." path) of
        SOME (EExn (e, _, _)) => if exn then EId (case owner of NONE => e | SOME i => view_cx i e) else raise No_Param (name ^ ": " ^ path)
      | SOME ent => view_ent owner ent
      | NONE => raise No_Param (name ^ ": " ^ path)))

(*A parameter of an inner functor that is only passed on from the outer one.*)
and outer_param (IM (Marker {id, owner = SOME f, arg, ...}, SOME owner)) (Param {path, ty, ...}) =
      (case ty of
        Dump.TCon ("type", _, [ty]) =>
          let val ty' = subst_ty (Inttab.lookup_list (! marker_types) id) ty
          in if is_formal_type f ty' then SOME (owner, type_param f ty') else NONE end
      | _ => (case lookup_path (! arg) (space_explode "." path) of SOME (EParam q) => SOME (owner, q) | _ => NONE))
  | outer_param _ _ = NONE

and view_ent NONE ent = ent
  | view_ent (SOME IK) ent = ent
  | view_ent (SOME inst) ent =
      (case ent of
        ETop (t, i) => ETop (t, Option.map (view_inst (SOME inst)) i)
      | EParam p => param_ent inst p
      | EExn (e, n, a) => EExn (view_cx inst e, n, a)
      | EId e => EId (view_cx inst e)
      | _ => ent)

and ent_cx ent =
  (case ent of
    EVar v => XVar v
  | ETop (t, i) => XTop (t, i)
  | EParam p => XParam p
  | EPrim (n, t) => XPrimRef (n, t)
  | EId e => e
  | ECon c => if #nullary c then XCon0 c else
      let val vs = map (fn _ => new_var "t" RV false) (1 upto #flat c)
      in XLam {pars = [if #flat c = 1 then P1 (hd vs) else PN vs], body = XCon (c, map XVar vs), ret = RV, name = "con", loc = no_loc} end
  | EExn (e, n, false) => XExn (e, n, XUnit)
  | EExn (e, n, true) =>
      let val v = new_var "t" RV false
      in XLam {pars = [P1 v], body = XExn (e, n, XVar v), ret = RV, name = "exn", loc = no_loc} end)

and view_cx IK e = e
  | view_cx inst e =
  (case e of
    XTop (t, i) => XTop (t, Option.map (view_inst (SOME inst)) i)
  | XSet (t, i, e) => XSet (t, Option.map (view_inst (SOME inst)) i, view_cx inst e)
  | XCall (c, i, es) => XCall (c, Option.map (view_inst (SOME inst)) i, map (view_cx inst) es)
  | XFun (c, i, k, es) => XFun (c, Option.map (view_inst (SOME inst)) i, k, map (view_cx inst) es)
  | XIs (e, c, i, k) => XIs (view_cx inst e, c, Option.map (view_inst (SOME inst)) i, k)
  | XParam p => ent_cx (param_ent inst p)
  | _ => map_cx (view_cx inst) e);

fun view_env inst (SEnv {vals, strs, typs}) =
  SEnv {vals = Symtab.map (K (view_ent (SOME inst))) vals, strs = Symtab.map (K (view_env inst)) strs, typs = typs};

end;
