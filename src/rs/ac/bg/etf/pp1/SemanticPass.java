package rs.ac.bg.etf.pp1;

import rs.ac.bg.etf.pp1.ast.*;

import java.security.cert.TrustAnchor;

import org.apache.log4j.Logger;

import java_cup.internal_error;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
public class SemanticPass extends VisitorAdaptor {
	// Init
	boolean errorDetected = false;
	Logger log = Logger.getLogger(getClass());

	public void report_error(String message, SyntaxNode info) {
		errorDetected = true;
		StringBuilder msg = new StringBuilder(message);
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.error(msg.toString());
	}

	public void report_info(String message, SyntaxNode info) {
		StringBuilder msg = new StringBuilder(message); 
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.info(msg.toString());
	}
	
	
	public boolean passed() {
		return !errorDetected;
	}
	
	// Semantic Pass
	private Struct boolTypeSt = Tab.find("bool").getType();
	
	private boolean mainFound = false;
	// ================================== Program ================================== 
	private Obj currProgramObj;
	
	@Override
	public void visit(ProgramName programName) {
		currProgramObj = Tab.insert(Obj.Prog, programName.getName(), Tab.noType);
		Tab.openScope();
			
	}
	
	@Override
	public void visit(Program program) {

		Tab.chainLocalSymbols(currProgramObj);
		Tab.closeScope();
		currProgramObj = null;
		if(!mainFound) {
			report_error("Ne postoji main funkcija", program);
		}
	}
	// ================================== Type ================================== 
	private Struct currTypeSt;
	
	@Override
	public void visit(Type type) {
		Obj typeObj = Tab.find(type.getType()); // probam da nadjem tip
		// tip ne postoji
		if(typeObj == Tab.noObj) {
			report_error("Nepostojeci tip: " + type.getType(), type);
			currTypeSt = Tab.noType;
		}
		// obj cvor postoji ali nije kind Type, vec je npr Prog
		else if(typeObj.getKind() != Obj.Type) { 
			report_error("Neispravan tip: " + type.getType(), type);
			currTypeSt = Tab.noType;
		}else {
			currTypeSt = typeObj.getType(); // dohvatam strukturni cvor
		}
			
	}
	
	
	// ================================== ConstDecl ================================== 	
	private int currConstVal;
	private Struct currConstTypeSt;
	
	@Override
	public void visit(ConstDeclDecl constDeclDecl) {
		Obj constObj = Tab.find(constDeclDecl.getName()); // probam da nadjem deklaraciju u universe
		// deklaracija vec postoji
		if(constObj != Tab.noObj) {
			report_error("Dvostruka definicija simbola kod konstante: "+constDeclDecl.getName(), constDeclDecl);
			return;
		}
		// int <= bool, char
		if(!currConstTypeSt.assignableTo(currTypeSt)) {
			report_error("Neispravna dodela konstanti: "+constDeclDecl.getName(), constDeclDecl);
			return;
		}
		constObj = Tab.insert(Obj.Con, constDeclDecl.getName(), currTypeSt);
		constObj.setAdr(currConstVal);
	}
	

	@Override
	public void visit(ConstVal_Number constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = Tab.intType;
	}
	
	@Override
	public void visit(ConstVal_Char constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = Tab.charType;
	}
	
	@Override
	public void visit(ConstVal_Bool constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = boolTypeSt;
	}
	
	// ================================== VarDecl ================================== 		

	@Override
	public void visit(VarDeclDecl_Ident varDecl_Ident) {
		if(currMethObj == null) {
			// pretrazi ceo universe
			if(Tab.find(varDecl_Ident.getName()) != Tab.noObj) {
				report_error("Dvostruka deklaracija simbola kod globalne varijable: " + varDecl_Ident.getName(), varDecl_Ident);
				return;
			}
			Tab.insert(Obj.Var, varDecl_Ident.getName(), currTypeSt);
		}else {
			// pretrazi samo lokalni scope
			if(Tab.currentScope().findSymbol(varDecl_Ident.getName()) != null) {
				report_error("Dvostruka deklaracija simbola kod lokalne varijable: " + varDecl_Ident.getName(), varDecl_Ident);
				return;
			}
			Obj o = Tab.insert(Obj.Var, varDecl_Ident.getName(), currTypeSt);
			o.setFpPos(0);
		}
		
			
	}
	
	@Override
	public void visit(VarDeclDecl_Array varDecl_Array) {
		if(currMethObj == null) {
			// pretrazi ceo universe
			if(Tab.find(varDecl_Array.getName()) != Tab.noObj) {
				report_error("Dvostruka deklaracija simbola kod globalne varijable: " + varDecl_Array.getName(), varDecl_Array);
				return;
			}
			Tab.insert(Obj.Var, varDecl_Array.getName(), new Struct(Struct.Array, currTypeSt));
		}else {
			// pretrazi samo lokalni scope
			if(Tab.currentScope().findSymbol(varDecl_Array.getName()) != null) {
				report_error("Dvostruka deklaracija simbola kod lokalne varijable: " + varDecl_Array.getName(), varDecl_Array);
				return;
			}
			Obj o = Tab.insert(Obj.Var, varDecl_Array.getName(), new Struct(Struct.Array, currTypeSt));
			o.setFpPos(0);
		}

		
			
	}
	
	// ================================== MethodDecl ================================== 
	private Obj currMethObj;
	private int currMethFormalParamCnt;
	
	@Override
	public void visit(MethodDeclRetName_T meth) {

		Obj methObj = Tab.find(meth.getName());
		if(methObj != Tab.noObj) {
			report_error("Dvostruka definicija metode: " + meth.getName(), meth);
			return;
		}
		
		if(meth.getName().equals("main")) {
			report_error("Funkcija main ima nevalidan povratni tip", meth);
			return;
		}
			
		
		currMethFormalParamCnt = 0;
		currMethObj = Tab.insert(Obj.Meth, meth.getName(), currTypeSt);
		Tab.openScope();
	}
	
	@Override
	public void visit(MethodDeclRetName_V meth) {
	
		Obj methObj = Tab.find(meth.getName());
		if(methObj != Tab.noObj) {
			report_error("Dvostruka definicija metode: " + meth.getName(), meth);
			return;
		}
		
		if(meth.getName().equals("main")) 
			mainFound = true;
		
		currMethFormalParamCnt = 0;
		currMethObj = Tab.insert(Obj.Meth, meth.getName(), Tab.noType);
		Tab.openScope();	
	}
	
	@Override
	public void visit(MethodDecl methDecl) {
		
		currMethObj.setLevel(currMethFormalParamCnt);
		Tab.chainLocalSymbols(currMethObj);
		Tab.closeScope();
		currMethObj = null;
	}
	
	// ================================== FormParamDecl ================================== 
	
	@Override
	public void visit(FormParamDecl_Ident decl) {
		if(currMethObj.getName().equals("main")) {
			report_error("Funkcija main ne sme imati formalne parametre", decl);
			return;
		}
		currMethFormalParamCnt++;
		// pretrazi samo lokalni scope
		if(Tab.currentScope().findSymbol(decl.getName()) != null) {
			report_error("Dvostruka deklaracija simbola kod formalnog parametra: " + decl.getName(), decl);
			return;
		}
		Obj o = Tab.insert(Obj.Var, decl.getName(), currTypeSt);
		o.setFpPos(1);
	}
	
	@Override
	public void visit(FormParamDecl_Array decl) {
		if(currMethObj.getName().equals("main")) {
			report_error("Funkcija main ne sme imati formalne parametre", decl);
			return;
		}
		currMethFormalParamCnt++;
		// pretrazi samo lokalni scope
		if(Tab.currentScope().findSymbol(decl.getName()) != null) {
			report_error("Dvostruka deklaracija simbola kod formalnog parametra: " + decl.getName(), decl);
			return;
		}
		Obj o = Tab.insert(Obj.Var, decl.getName(), new Struct(Struct.Array, currTypeSt));
		o.setFpPos(1);
		
	}
	
	// ================================== EnumDecl ================================== 
	
	private Struct currEnumSt;
	private int currEnumVal;
	
	@Override
	public void visit(EnumDeclName enumStart) {
		if(Tab.find(enumStart.getName()) != Tab.noObj) {
			report_error("Dvostruka definicija simbola kod nabrajanja: " + enumStart.getName(), enumStart);
			return;
		}
		
		currEnumVal = 0;
		
		currEnumSt =  new Struct(Struct.Enum);
		
		Tab.insert(Obj.Type, enumStart.getName(), currEnumSt);
		Tab.openScope();
		
	}
	
	@Override
	public void visit(EnumDecl enumEnd) {

		Tab.chainLocalSymbols(currEnumSt); // chain membere
		Tab.closeScope();
		currEnumSt = null;
	}
	
	@Override
	public void visit(EnumValue_Ident ident) {
		if(Tab.currentScope().findSymbol(ident.getName()) != null) {
			report_error("Dvostruka definicija simbola: " + ident.getName(), ident);
			return;
		}
		Obj o = Tab.insert(Obj.Con, ident.getName(), Tab.intType);
		o.setAdr(currEnumVal++);
		
			
	}
	
	@Override
	public void visit(EnumValue_IdentEqNum ident) {
		if(Tab.currentScope().findSymbol(ident.getName()) != null) {
			report_error("Dvostruka definicija simbola: " + ident.getName(), ident);
			return;
		}
		currEnumVal = ident.getValue();
		Obj o = Tab.insert(Obj.Con, ident.getName(), Tab.intType);
		o.setAdr(currEnumVal++);
		
	}
	
	
	// ================================== DesignatorStatement ================================== 
	
	// ================================== DesignatorStmt_Assign ================================== 
	@Override
	public void visit(DesignatorStmt_Assign dsAssign) {
		
		Obj o = dsAssign.getDesignator().node.obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip kome se dodeljuje: " + o.getName(), dsAssign);
			return;
		}
		System.out.println("Is Expr Single Enum Type: " + dsAssign.getExpr().node.isExprSingleEnum);
		Struct exprStruct = dsAssign.getExpr().node.struct; // u struct je tip expr
		Struct desigStruct = dsAssign.getDesignator().node.obj.getType(); 
		
		if(dsAssign.getExpr().node.isExprSingleEnum && desigStruct != Tab.intType) {
			exprStruct = dsAssign.getExpr().node.enumTypeSt;
			
		}
		
		System.out.println("Expr tip: " + exprStruct.getKind() + " Desig tip: " + desigStruct.getKind());
		if(!exprStruct.assignableTo(desigStruct)) {
			report_error("Nevalidna dodela simbolu: " + o.getName(), dsAssign);
			return;
		}
	}
	
	
	// ================================== DesignatorStmt_Inc ================================== 
	@Override
	public void visit(DesignatorStmt_Inc dsInc) {
		Obj o = dsInc.getDesignator().node.obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip koji se inkrementira: " + o.getName(), dsInc);
			return;
		}
		
		if(o.getType() != Tab.intType) {
			report_error("Samo tip int sme da se inkrementira: " + o.getName(), dsInc);
			return;
		}
	}
	
	// ================================== DesignatorStmt_Dec ================================== 
	@Override
	public void visit(DesignatorStmt_Dec dsDec) {
		Obj o = dsDec.getDesignator().node.obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip koji se dekrementira: " + o.getName(), dsDec);
			return;
		}	
		
		if(o.getType() != Tab.intType) {
			report_error("Samo tip int sme da se dekrementira: " + o.getName(), dsDec);
			return;
		}
	}
		
	// ================================== DesignatorStmt_Call ================================== 
	@Override
	public void visit(DesignatorStmt_Call dsCAll) {
		Obj o = dsCAll.getDesignator().node.obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Meth) {
			report_error("Simbol mora biti globalna funkcija glavnog programa: " + o.getName(), dsCAll);
			return;
		}	
		
	}

	// ================================== Expr ================================== 
	@Override 
	public void visit(Expr_Ternary tern) {
		// provera??
		tern.node = new Node();
		tern.node.struct = boolTypeSt;
		
	}
	@Override 
	public void visit(Expr_NonTernary nontern) {
		nontern.node = new Node(nontern.getNonTernary().node);
//		nontern.node.struct = nontern.getNonTernary().node.struct;
//		nontern.node.enumTypeSt = nontern.getNonTernary().node.enumTypeSt;
//		nontern.node.isExprSingleEnum = nontern.getNonTernary().node.isExprSingleEnum;
		
		
	}
	@Override 
	public void visit(NonTernary nontern) {
		nontern.node = new Node(nontern.getAddopTerms().node);
//		nontern.node.struct = nontern.getAddopTerms().node.struct;
//		nontern.node.enumTypeSt = nontern.getAddopTerms().node.enumTypeSt;
//		nontern.node.isExprSingleEnum = nontern.getAddopTerms().node.isExprSingleEnum;
	}
	
	@Override 
	public void visit(AddopTermsList term) {
		term.node = new Node();
		term.node.isExprSingleEnum = false; // vise operanda, nema samo enum!
		// provera kompatibilnosti?? vec su int??
		if(term.getAddopTerms().node.struct != Tab.intType || term.getTerm().node.struct != Tab.intType) {
			report_error("Oba term kod sabiranja moraju biti int tipa", term);
			term.node.struct = Tab.noType;
			return;
		}
		
		term.node.struct = Tab.intType ;
		
	}
	@Override 
	public void visit(AddopTerms_Term term) {
		term.node = new Node(term.getTerm().node);
//		term.node.struct = term.getTerm().node.struct;
//		term.node.enumTypeSt = term.getTerm().node.enumTypeSt;
//		term.node.isExprSingleEnum = term.getTerm().node.isExprSingleEnum;
		
		
	}
	@Override 
	public void visit(Term term) {
		term.node = new Node(term.getMulopFactors().node);
//		term.node.struct = term.getMulopFactors().node.struct;
//		term.node.enumTypeSt = term.getMulopFactors().node.enumTypeSt;
//		term.node.isExprSingleEnum = term.getMulopFactors().node.isExprSingleEnum;
	}
	@Override 
	public void visit(MulopFactors_Factor fact) {
		fact.node = new Node(fact.getFactor().node);
//		fact.node.struct = fact.getFactor().node.struct;
//		fact.node.enumTypeSt = fact.getFactor().node.enumTypeSt;
//		fact.node.isExprSingleEnum = fact.getFactor().node.isExprSingleEnum;
		
		
	}
	@Override 
	public void visit(MulopFactorsList fact) {
		fact.node = new Node();
		fact.node.isExprSingleEnum = false; // vise operanda, nema samo enum!
		if(fact.getMulopFactors().node.struct != Tab.intType || fact.getFactor().node.struct != Tab.intType) {
			report_error("Oba faktora kod mnozenja moraju biti int tipa", fact);
			fact.node.struct = Tab.noType;
			return;
		}
		
		fact.node.struct = Tab.intType;
	}
	
	// [-] factor
	@Override 
	public void visit(Factor fact) {
		fact.node = new Node();
		if(fact.getUnaryMinus() instanceof UnaryMinus_Exist) {
			if(fact.getFactors().node.struct == Tab.intType) {
				// enum ili int
				fact.node.struct = Tab.intType;
				// ako je enum ne sme se negirati tako da
				// ako je enum, postace obican int od sada!
				fact.node.isExprSingleEnum = false; 
			}
			else { 
				report_error("Nevalidni tip za negaciju", fact);
				fact.node.struct = Tab.noType;
			}
			return;
		}
		// nema minus - jos uvek moze biti samo enum
		fact.node.struct = fact.getFactors().node.struct;
		fact.node.enumTypeSt = fact.getFactors().node.enumTypeSt;
		fact.node.isExprSingleEnum = fact.getFactors().node.isExprSingleEnum;
		
		
	}
	
	// postavljanje osnovnih tipova koji mogu biti faktori
	@Override
	public void visit(Factors_Num fact) {
		fact.node = new Node();
		fact.node.struct = Tab.intType;
	}
	@Override
	public void visit(Factors_Char fact) {
		fact.node = new Node();
		fact.node.struct = Tab.charType;
	}
	@Override
	public void visit(Factors_Bool fact) {
		fact.node = new Node();
		fact.node.struct = boolTypeSt;
	}
	@Override
	public void visit(Factors_NewArray fact) { 
		fact.node = new Node();
		// equals?
		if(fact.getExpr().node.struct != Tab.intType) {
			report_error("Broj elemenata niza mora biti int", fact);
			fact.node.struct = Tab.noType;
			return;
		}
		// vec je Type proverio da li postoji tip
		fact.node.struct = new Struct(Struct.Array, currTypeSt);
		
	}
	@Override
	public void visit(Factors_Paren fact) {
		fact.node = new Node(fact.getExpr().node);
//		fact.node.struct = fact.getExpr().node.struct;
//		fact.node.enumTypeSt = fact.getExpr().node.enumTypeSt;
//		fact.node.isExprSingleEnum = fact.getExpr().node.isExprSingleEnum;
	}
	@Override
	public void visit(Factors_Designator fact) {
		fact.node = new Node();
		if(fact.getDesignator().node.isExprSingleEnum) {
			fact.node.enumTypeSt = fact.getDesignator().node.enumTypeSt; 
			fact.node.struct = Tab.intType; // ovo je tip za expr
			fact.node.isExprSingleEnum =  true; 
		}else
			fact.node.struct = fact.getDesignator().node.obj.getType();
		
//		 System.out.println(fact.struct.getKind());// problem jer vraca tip struct za element struct
	}
	@Override
	public void visit(Factors_Call fact) {
		fact.node = new Node();
		Obj o = fact.getDesignator().node.obj;
		if(o == Tab.noObj) {
//			report_error("Simbol faktor ne postoji " + o.getName(), fact);
			fact.node.struct = Tab.noType;
			return;
		}
			
		
		if(o.getKind() != Obj.Meth) {
			report_error("Simbol faktor mora biti globalna funkcija glavnog programa: " + o.getName(), fact);
			fact.node.struct = Tab.noType;
			return;
		}	
		if(fact.getDesignator().node.isExprSingleEnum) {
			
			fact.node.enumTypeSt = fact.getDesignator().node.enumTypeSt; 
			fact.node.struct = Tab.intType; // ovo je tip za expr
			fact.node.isExprSingleEnum =  true; 
		}else
		// kod metoda ovo je povratna vrednost
		fact.node.struct = o.getType(); // enum type ako fja vraca enum
		
	}
	
	// ================================== Designator ================================== 
	
	
	// ================================== Designator_Ident ================================== 
	// u polje obj ubacim tip designatora, nadklase ce proveravati konteksne uslove
	@Override
	public void visit(Designator_Ident designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		designator.node.obj = o; 
		if(o.getType().getKind() == Struct.Enum) {
			designator.node.enumTypeSt = o.getType(); // upisem odakle potice ovaj int
			designator.node.isExprSingleEnum = true;
		}
		
		
	}
	
	
	// ================================== Designator_Array ================================== 
	@Override
	public void visit(Designator_Array designator) {
		designator.node = new Node();
		Obj o = designator.getDesignatorArrayName().node.obj;
		
		if(o == Tab.noObj) {
			designator.node.obj = Tab.noObj;
			return;
		}
		// sigurno je nizovskog tipa
		
		if(designator.getExpr().node.struct != Tab.intType) {
			report_error("Indeksiranje ne int vrednostima", designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		// obj je sad elem tj pristup nizu, struct mu je npr int
		designator.node.obj = new Obj(Obj.Elem, o.getName() + "[?]", o.getType().getElemType());
		if(o.getType().getElemType().getKind() == Struct.Enum) {
			designator.node.enumTypeSt = o.getType().getElemType(); // upisem odakle potice ovaj int
			designator.node.isExprSingleEnum = true;
		}

	}
	
	@Override
	public void visit(DesignatorArrayName designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		if(o.getType().getKind() != Struct.Array) {
			report_error("Simbol nije nizovskog tipa: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		designator.node.obj = o;

	}
	
	// ================================== Designator_IdentDotIdent ================================== 
	
	@Override
	public void visit(Designator_IdentDotIdent designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog nabrajanja: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		if(o.getKind() != Obj.Type || o.getType().getKind() != Struct.Enum) {
			report_error("Simbol nije tipa nabrajanja: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
	
		for(Obj field: o.getType().getMembers()) {
			if(field.getName().equals(designator.getField())) {
				designator.node.obj = field; // con int
				designator.node.enumTypeSt = o.getType(); // upisem odakle potice ovaj int 
				
				designator.node.isExprSingleEnum = true;
				return;
			}
		}
		
		report_error("Simbol: " + designator.getField() + " ne postoji u nabrajanju: " + designator.getName(), designator);
	}
	
	
	// ================================== Designator_Length ================================== 
	@Override
	public void visit(Designator_Length designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		if(o.getType().getKind() != Struct.Array) {
			report_error("Simbol, cija se duzina dohvata, nije nizovskog tipa: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		designator.node.obj = new Obj(Obj.Con, o.getName()+".length", Tab.intType);
	}
	
}
