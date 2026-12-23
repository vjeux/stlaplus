(*
    Writes the typed parse tree as text, for the translator to Blood.

    This file is an addition to Poly/ML and is distributed under the same license:

    This library is free software; you can redistribute it and/or
    modify it under the terms of the GNU Lesser General Public
    License version 2.1 as published by the Free Software Foundation.

    This library is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
    Lesser General Public License for more details.
*)

functor DUMP_PARSETREE (

    structure BASEPARSETREE : BaseParseTreeSig
    structure STRUCTVALS : STRUCTVALSIG
    structure TYPETREE : TYPETREESIG

    sharing STRUCTVALS.Sharing = TYPETREE.Sharing = BASEPARSETREE.Sharing

) =
struct
    open STRUCTVALS TYPETREE BASEPARSETREE

    (* The file is opened for each program, since a saved state cannot hold an open one. *)
    val buffer: string list ref = ref []

    fun fileName () =
        case OS.Process.getEnv "POLY_DUMP" of
            SOME "" => NONE
        |   other => other
    fun enabled () = isSome (fileName ())
    fun out s = buffer := s :: ! buffer
    fun flush () =
        case fileName () of
            NONE => buffer := []
        |   SOME name =>
            let
                val f = TextIO.openAppend name
                val pid = SysWord.toString (Posix.Process.pidToWord (Posix.ProcEnv.getpid ()))
            in
                TextIO.output (f, "(Pid \"" ^ pid ^ "\")\n");
                List.app (fn s => TextIO.output (f, s)) (List.rev (! buffer));
                TextIO.closeOut f;
                buffer := []
            end
    fun num n = out (" " ^ FixedInt.toString n)
    fun int n = out (" " ^ Int.toString n)
    fun quote s = "\"" ^ String.toString s ^ "\""
    fun str s = out (" " ^ quote s)

    (* Numbers for strings: file names, types, values. *)
    fun table letter =
    let
        val entries: (string * int) list Array.array = Array.array (4093, [])
        val count = ref 0
        fun hash s = CharVector.foldl (fn (c, h) => (h * 31 + Char.ord c) mod 4093) 7 s
    in
        fn s =>
        let
            val h = hash s
            val l = Array.sub (entries, h)
        in
            case List.find (fn (t, _) => t = s) l of
                SOME (_, n) => out (" " ^ letter ^ Int.toString n)
            |   NONE =>
                let
                    val n = ! count
                in
                    count := n + 1;
                    Array.update (entries, h, (s, n) :: l);
                    out (" (=" ^ letter ^ " " ^ Int.toString n ^ " " ^ s ^ ")")
                end
        end
    end
    val fileTable = table "f"
    val typeTable = table "t"
    val valueTable = table "v"
    fun file s = fileTable (quote s)

    fun loc ({file=f, startLine, startPosition, endLine, endPosition}: location) =
        (file f; num startLine; num startPosition; num endLine; num endPosition)

    (* A type, with abbreviations expanded. *)
    fun typeString t =
    let
        val vars: typeVarForm list ref = ref []
        fun varNo tv =
        let
            fun find ([], n) = (vars := ! vars @ [tv]; n)
            |   find (v :: vs, n) = if sameTv (v, tv) then n else find (vs, n + 1)
        in
            find (! vars, 0)
        end
        fun show t =
            case eventual t of
                TypeVar tv =>
                (
                    case tvValue tv of
                        LabelledType {recList, fullList} => (* flexible record that was never fixed *)
                            "(X" ^ String.concat (map field recList) ^ ")"
                    |   OverloadSet {typeset} =>
                            "(O" ^ String.concat (map (fn c => " " ^ constr c) typeset) ^ ")"
                    |   _ => "(V " ^ Int.toString (varNo tv) ^ (if tvEquality tv then " 1)" else " 0)")
                )
            |   TypeConstruction {constr=c, args, ...} =>
                    if tcIsAbbreviation c
                    then show (makeEquivalent (c, args))
                    else "(C " ^ constr c ^ String.concat (map (fn a => " " ^ show a) args) ^ ")"
            |   FunctionType {arg, result} => "(F " ^ show arg ^ " " ^ show result ^ ")"
            |   LabelledType {recList, ...} => "(R" ^ String.concat (map field recList) ^ ")"
            |   OverloadSet {typeset} => "(O" ^ String.concat (map (fn c => " " ^ constr c) typeset) ^ ")"
            |   BadType => "(B)"
            |   EmptyType => "(E)"
        and field {name, typeof} = " " ^ quote name ^ " " ^ show typeof
        and constr c =
        let
            val TypeId {description={location={file, startLine, startPosition, ...}, name, ...}, ...} = tcIdentifier c
        in
            quote (tcName c) ^ " " ^ quote name ^ " " ^ quote file ^ " " ^ FixedInt.toString startLine
                ^ " " ^ FixedInt.toString startPosition
        end
    in
        show t
    end
    fun ty t = typeTable (typeString t)

    fun dependent d =
        case d of
            Print => "Print" | GetPretty => "GetPretty" | MakeString => "MakeString" | AddPretty => "AddPretty"
        |   Equal => "Equal" | NotEqual => "NotEqual" | AddOverload => "AddOverload" | TypeDep => "TypeDep"
        |   GetLocation => "GetLocation"

    (* The number of fields if the argument of a constructor is written as a tuple or record. *)
    fun flatness (FunctionType {arg=LabelledType {recList, ...}, ...}) = List.length recList
    |   flatness (FunctionType _) = 1
    |   flatness _ = 0

    fun location l = "\"" ^ String.toString (#file l) ^ "\" " ^ FixedInt.toString (#startLine l) ^ " " ^ FixedInt.toString (#startPosition l)

    fun value (Value {name, typeOf, access, class, locations, ...}) =
        valueTable (
            "(" ^ quote name ^
            (
                case class of
                    ValBound => " v"
                |   PattBound => " p"
                |   Exception => " x " ^ Int.toString (flatness typeOf)
                |   Constructor {nullary, ofConstrs} => " c " ^ (if nullary then "0 " else Int.toString (flatness typeOf) ^ " ") ^ Int.toString ofConstrs
            ) ^
            (
                case access of
                    Global _ => " G" | Local _ => " L" | Selected _ => " S" | Formal _ => " F"
                |   Overloaded d => " O" ^ dependent d
            ) ^
            String.concat (
                map (fn DeclaredAt l => " D " ^ location l | OpenedAt l => " O " ^ location l
                      | StructureAt l => " S " ^ location l | SequenceNo _ => "") locations) ^
            ")")

    (* A type constructor and its value constructors. *)
    fun typeSet (TypeConstrSet (c, constrs)) =
    (
        out "(T"; str (tcName c);
        (
            case constrs of
                [] => ()
            |   _ => List.app (fn v => (value v; ty (valTypeOf v))) constrs
        );
        out ")"
    )

    fun fixity (Infix n) = "l " ^ Int.toString n
    |   fixity (InfixR n) = "r " ^ Int.toString n
    |   fixity Nonfix = "n 0"

    fun node (tag, l, body) = (out ("\n(" ^ tag); loc l; body (); out ")")
    fun list f l = (out " ("; List.app f l; out ")")

    fun tree t =
        case t of
            Ident {name, expType, value=v, location, ...} =>
                node ("Id", location, fn () => (str name; ty (! expType); value (! v)))
        |   Literal {converter, expType, literal, location} =>
                node ("Lit", location, fn () => (str (valName converter); str literal; ty (! expType)))
        |   Applic {f, arg, location, isInfix, expType} =>
                node ("App", location, fn () => (out (if isInfix then " 1" else " 0"); ty (! expType); tree f; tree arg))
        |   Cond {test, thenpt, elsept, location, ...} =>
                node ("If", location, fn () => (tree test; tree thenpt; tree elsept))
        |   TupleTree {fields, location, expType} =>
                node ("Tup", location, fn () => (ty (! expType); List.app tree fields))
        |   ValDeclaration {dec, location, ...} =>
                node ("Val", location, fn () =>
                    List.app (fn ValBind {dec, exp, line, isRecursive, ...} =>
                        node ("Vb", line, fn () => (out (if isRecursive then " 1" else " 0"); tree dec; tree exp))) dec)
        |   FunDeclaration {dec, location, ...} =>
                node ("Fun", location, fn () =>
                    List.app (fn FValBind {clauses, numOfPatts, functVar, argType, resultType, location} =>
                        node ("Fb", location, fn () =>
                        (
                            int (! numOfPatts); value (! functVar); ty (valTypeOf (! functVar)); ty (! resultType);
                            List.app (fn FValClause {dec={ident={name, location, ...}, isInfix, args, ...}, exp, line, ...} =>
                                node ("Cl", line, fn () =>
                                    (str name; loc location; out (if isInfix then " 1" else " 0"); list tree args; tree exp))) clauses
                        ))) dec)
        |   OpenDec {decs, variables, structures, location, ...} =>
                node ("Open", location, fn () =>
                (
                    list (fn {name, ...} => str name) decs;
                    list value (! variables);
                    list (fn Struct {name, ...} => str name) (! structures)
                ))
        |   Constraint {value, location, ...} =>
                node ("Con", location, fn () => tree value)
        |   Layered {var, pattern, location} =>
                node ("As", location, fn () => (tree var; tree pattern))
        |   Fn {matches, location, expType} =>
                node ("Fn", location, fn () => (ty (! expType); List.app match matches))
        |   Localdec {decs, body, isLocal, varsInBody, location} =>
                node (if isLocal then "Local" else "Let", location, fn () =>
                    (list (tree o #1) decs; list (tree o #1) body; list value (! varsInBody)))
        |   TypeDeclaration (binds, location) =>
                node ("Type", location, fn () => List.app (fn TypeBind {tcon, ...} => typeSet (! tcon)) binds)
        |   AbsDatatypeDeclaration {isAbsType, typelist, withtypes, declist, location, ...} =>
                node (if isAbsType then "Abstype" else "Datatype", location, fn () =>
                (
                    list (fn DatatypeBind {tcon, nameLoc, ...} => typeSet (! tcon)) typelist;
                    list (tree o #1) declist
                ))
        |   DatatypeReplication {newType, oldType, location, ...} =>
                node ("Repl", location, fn () => (str newType; str oldType))
        |   ExpSeq (l, location) =>
                node ("Seq", location, fn () => List.app (tree o #1) l)
        |   Directive {tlist, fix, location} =>
                node ("Fix", location, fn () => (out (" " ^ fixity fix); List.app str tlist))
        |   ExDeclaration (l, location) =>
                node ("Exn", location, fn () =>
                    List.app (fn ExBind {name, previous, ofType, value=v, nameLoc, ...} =>
                        node ("Eb", nameLoc, fn () =>
                            (str name; value (! v); ty (valTypeOf (! v)); case previous of EmptyTree => () | _ => tree previous))) l)
        |   Raise (e, location) =>
                node ("Raise", location, fn () => tree e)
        |   HandleTree {exp, hrules, location, ...} =>
                node ("Handle", location, fn () => (tree exp; List.app match hrules))
        |   While {test, body, location, ...} =>
                node ("While", location, fn () => (tree test; tree body))
        |   Case {test, match=m, location, expType, ...} =>
                node ("Case", location, fn () => (ty (! expType); tree test; List.app match m))
        |   Andalso {first, second, location} =>
                node ("And", location, fn () => (tree first; tree second))
        |   Orelse {first, second, location} =>
                node ("Or", location, fn () => (tree first; tree second))
        |   Labelled {recList, frozen, expType, location} =>
                node ("Rec", location, fn () =>
                (
                    out (if frozen then " 1" else " 0"); ty (! expType);
                    List.app (fn {name, valOrPat, ...} => (str name; tree valOrPat)) recList
                ))
        |   Selector {name, labType, typeof, location} =>
                node ("Sel", location, fn () => (str name; ty labType; ty typeof))
        |   List {elements, location, expType} =>
                node ("List", location, fn () => (ty (! expType); List.app tree elements))
        |   EmptyTree => out " (Empty)"
        |   WildCard location => node ("Wild", location, fn () => ())
        |   Unit location => node ("Unit", location, fn () => ())
        |   Parenthesised (e, location) => node ("Par", location, fn () => tree e)

    and match (MatchTree {vars, exp, location, ...}) =
        node ("M", location, fn () => (tree vars; tree exp))
end;
