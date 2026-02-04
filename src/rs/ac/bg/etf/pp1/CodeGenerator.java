package rs.ac.bg.etf.pp1;

import rs.ac.bg.etf.pp1.ast.*;
import org.apache.log4j.Logger;

import java_cup.internal_error;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
import rs.etf.pp1.mj.runtime.Code;

public class CodeGenerator extends VisitorAdaptor {
	private int mainPc = 0;

	public int getMainPc() {
		return mainPc;
	}
	public CodeGenerator(){
        // ord i chr 
        Obj ordMeth = Tab.find("ord");
        Obj chrMeth= Tab.find("chr");
        ordMeth.setAdr(Code.pc);
        chrMeth.setAdr(Code.pc);
        Code.put(Code.enter);	Code.put(1);	Code.put(1);
        Code.put(Code.load_n); // arg 0
        Code.put(Code.exit);
        Code.put(Code.return_);
        // len 
        Obj lenMeth = Tab.find("len");
        lenMeth.setAdr(Code.pc);
        Code.put(Code.enter);	Code.put(1);	Code.put(1);
        Code.put(Code.load_n); // arg 0
        Code.put(Code.arraylength);
        Code.put(Code.exit);
        Code.put(Code.return_);
	}
	// ================================== MethodDecl ================================== 

	@Override
	public void visit(MethodDeclRetName_T meth) {
		int b1 = meth.obj.getLevel(), b2 = meth.obj.getLocalSymbols().size();
		meth.obj.setAdr(Code.pc);
		
		Code.put(Code.enter);	Code.put(b1);	Code.put(b2);
	}

	@Override
	public void visit(MethodDeclRetName_V meth) {
		int b1 = meth.obj.getLevel(), b2 = meth.obj.getLocalSymbols().size();
		meth.obj.setAdr(Code.pc);
		if(meth.obj.getName().equals("main"))
			this.mainPc = Code.pc;
		
		Code.put(Code.enter);	Code.put(b1);	Code.put(b2);
	}
	
	@Override
	public void visit(MethodDecl methDecl) {
		Code.put(Code.exit);
		Code.put(Code.return_);
	}

	// ================================== Statements ================================== 
	
	// ================================== Statement_Print ==================================
	@Override
	public void visit(Statement_Print stm) {
		int width;
		if(stm.getOptionalPrintParam() instanceof OptionalPrintParam_Exist) 
			width = ((OptionalPrintParam_Exist)(stm.getOptionalPrintParam())).getVal();
		else
			width = 0;
		
		
		// val na exprStack
		Code.loadConst(width);
		if(stm.getExpr().node.struct.equals(Tab.charType)) 
			Code.put(Code.bprint);
		else
			Code.put(Code.print);	
	}
	// ================================== Statement_Read ==================================
	@Override
	public void visit(Statement_Read stm) {
		if(stm.getDesignator().node.obj.getType().equals(Tab.charType)) 
			Code.put(Code.bread);
		else
			Code.put(Code.read);
		Code.store(stm.getDesignator().node.obj);
	}
	// ================================== Statement_Return ==================================
	public void visit(Statement_Return stm) {
		Code.put(Code.exit);
		Code.put(Code.return_);
	}
	
	public void visit(Statement_ReturnExpr stm) {
		// retval na exprStack nakon evaluacije izraza
		Code.put(Code.exit);
		Code.put(Code.return_);
	}
	// ================================== DesignatorStatement ================================== 
	
	// ================================== DesignatorStmt_Assign ================================== 
	@Override
	public void visit(DesignatorStmt_Assign dsAssign) {
		Code.store(dsAssign.getDesignator().node.obj);
	}
	
	// ================================== DesignatorStmt_Inc ================================== 
	@Override
	public void visit(DesignatorStmt_Inc dsInc) {
		if(dsInc.getDesignator().node.obj.getKind() == Obj.Elem)
			Code.put(Code.dup2);
		Code.load(dsInc.getDesignator().node.obj);
		Code.loadConst(1);
		Code.put(Code.add);
		Code.store(dsInc.getDesignator().node.obj);
	}
	// ================================== DesignatorStmt_Dec ================================== 
	@Override
	public void visit(DesignatorStmt_Dec dsDec) {
		if(dsDec.getDesignator().node.obj.getKind() == Obj.Elem)
			Code.put(Code.dup2);
		Code.load(dsDec.getDesignator().node.obj);
		Code.loadConst(1);
		Code.put(Code.sub);
		Code.store(dsDec.getDesignator().node.obj);
	}
	// ================================== DesignatorStmt_Call ================================== 
	@Override
	public void visit(DesignatorStmt_Call dsCall) {
		// argumente stavimo na exprStack
		short s =  (short) (((short)dsCall.getDesignator().node.obj.getAdr()) - ((short)Code.pc));
		Code.put(Code.call);	Code.put((s)>>8);	Code.put(s);
		Code.put(Code.pop);
	}
	// ================================== Expr ==================================

	// ================================== Factor ================================== 
	@Override
	public void visit(Factor fact) {
		if(fact.getUnaryMinus() instanceof UnaryMinus_Exist) 
			Code.put(Code.neg);
	}
	// ================================== AddopTerms ================================== 
	@Override 
	public void visit(AddopTermsList term) {
		// val1, val2 na exprStack
		if(term.getAddop() instanceof Addop_Plus) 
			Code.put(Code.add);
		else if (term.getAddop() instanceof Addop_Minus) 
			Code.put(Code.sub);
		else 
			System.err.println("Greska [AddopTermsList]");
	}
	
	// ================================== MulopFactors ==================================
	@Override 
	public void visit(MulopFactorsList fact) {
		// val1, val2 na exprStack
		if(fact.getMulop() instanceof Mulop_Div) 
			Code.put(Code.div);
		else if (fact.getMulop() instanceof Mulop_Mod) 
			Code.put(Code.rem);
		else if(fact.getMulop() instanceof Mulop_Mul)
			Code.put(Code.mul);
		else 
			System.err.println("Greska [MulopFactorsList]");
	}
	
	// ================================== Factor ==================================
	@Override
	public void visit(Factors_Num fact) {
		Code.loadConst(fact.getN1());
	}
	
	@Override
	public void visit(Factors_Char fact) {
		Code.loadConst(fact.getC1());
	}
	
	@Override
	public void visit(Factors_Bool fact) {
		Code.loadConst(fact.getB1());
	}
	
	@Override
	public void visit(Factors_Designator fact) {
		// ako je arr.length onda to nije u compile time vec runtime, pa se nece ucitavati ovde
		// vec ce arraylength instrukcija postaviti na stek
		if(fact.getDesignator().node.arrayLenObj == null) 
			Code.load(fact.getDesignator().node.obj);
	}
	
	// nizovi
	@Override
	public void visit(Factors_NewArray newArray) {
		byte b;
		if(newArray.node.struct.getElemType().equals(Tab.charType))
			b = 0;
		else 
			b = 1;
		// duzina niza na exprStack
		Code.put(Code.newarray);	Code.put(b);
	}
	
	@Override
	public void visit(Factors_Call factCall) {
		// argumente stavimo na exprStack
		short s =  (short) (((short)factCall.getDesignator().node.obj.getAdr()) - ((short)Code.pc));
		Code.put(Code.call);	Code.put((s)>>8);	Code.put(s);
//		Code.put(Code.pop); // ne treba jer kad je faktor onda se koristi povratna vrednost
	}
	
	// ================================== Designator ================================== 					
	@Override
	public void visit(DesignatorArrayName arrayAdr) {
		Code.load(arrayAdr.node.obj); // stavim adr niza na exprStack
	}
	
	@Override
	public void visit(Designator_Length arrayLen) {
		Code.load(arrayLen.node.arrayLenObj);
		Code.put(Code.arraylength);
	}
}
