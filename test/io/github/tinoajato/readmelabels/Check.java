package io.github.tinoajato.readmelabels;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Proxy;
import java.util.Map;
import org.eclipse.core.resources.*;

public class Check {
    static int count;
    static void test(boolean ok) {
        if (!ok) throw new AssertionError("Test " + (count + 1));
        count++;
    }
    static InputStream input(String s) { return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)); }
    static void check(String s, String expected) throws IOException {
        test(Caption.read(input(s), "neman").equals(expected));
    }
    static <T> T mock(Class<T> type, Map<String,Object> props) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (p,m,args) -> props.get(m.getName())));
    }
    static IResourceDelta delta(String name, IResourceDelta... children) {
        IResource resource = mock(IResource.class, Map.of("getName",name));
        return mock(IResourceDelta.class,Map.of("getKind",IResourceDelta.CHANGED,"getFlags",0,
            "getAffectedChildren",children,"getResource",resource));
    }
    public static void main(String[] args) throws Exception {
        check("", "");
        check("# Neman", "");
        check("# neman — Аватары", "Аватары");
        check("\uFEFF# Лучоса\r\n", "Лучоса");
        check("# Заголовок\n<!-- eclipse-description: Аватары Битрикс24 -->", "Аватары Битрикс24");
        check("<!-- eclipse-description: -->\n# Имя", "");
        check("## Подзаголовок", "");
        check("```md\n<!-- eclipse-description: Пример -->\n```\n# Имя", "Имя");
        check("~~~\n# Пример\n~~~\n# Имя ###", "Имя");
        check("# " + "я".repeat(80), "я".repeat(63)+"…");
        check("x".repeat(66000)+"\n# Имя", "");
        check("# Первый\n# Второй", "Первый");
        test(ProjectLabels.relevant(delta("",delta("neman",delta("README.md")))));
        test(!ProjectLabels.relevant(delta("",delta("neman",delta("src",delta("README.md"))))));
        test(!ProjectLabels.relevant(delta("",delta("neman",delta("pom.xml")))));
        IFile file=mock(IFile.class,Map.of("exists",true,"getContents",input("# Рабочий проект")));
        IProject project=mock(IProject.class,Map.of("getName","test","getFile",file,"isAccessible",true));
        test(ProjectLabels.caption(project).equals("Рабочий проект"));
        System.out.println("PASS: " + count);
    }
}
