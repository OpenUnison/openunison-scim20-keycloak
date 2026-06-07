package io.openunison.provisioning.customtarget;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.tremolosecurity.config.util.ConfigManager;
import com.tremolosecurity.openunison.OpenUnisonConfigManager;
import com.tremolosecurity.provisioning.core.Group;
import com.tremolosecurity.provisioning.core.User;
import com.tremolosecurity.provisioning.core.Workflow;
import com.tremolosecurity.provisioning.core.WorkflowImpl;
import com.tremolosecurity.proxy.util.ProxyConstants;
import com.tremolosecurity.saml.Attribute;
import com.tremolosecurity.server.GlobalEntries;
import com.tremolosecurity.provisioning.core.providers.BasicDB;
import com.tremolosecurity.provisioning.core.providers.JavaScriptTarget;
import com.tremolosecurity.provisioning.testing.LoadTargetFromYAML;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.sql.Array;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class KeycloakTargetTest {


    private static ConfigManager cfgMgr;
	private static HashMap<String, Object> request;
    private static JavaScriptTarget jstarget;
    private static JavaScriptTarget jstargetsimple;
    private static BasicDB appdb;

    @BeforeAll
    public static void setUpBeforeClass() throws Exception {

        request = new HashMap<String,Object>();
		
		request.put("APPROVAL_ID", 0);
		Workflow wf = new WorkflowImpl();
		request.put("WORKFLOW", wf);

        HashMap<String,Attribute> cfg = new HashMap<String,Attribute>();
        
        System.setProperty("com.tremolosecurity.unison.unisonServicePropsPath",System.getProperty("user.dir") + "/src/test/openunison/WEB-INF/unisonService.props");
        cfgMgr = new OpenUnisonConfigManager(System.getProperty("user.dir") + "/src/test/openunison/WEB-INF/autoidm-config.xml",null,"proxy",null);
		cfgMgr.initialize("proxy");
		GlobalEntries.getGlobalEntries().set(ProxyConstants.CONFIG_MANAGER,cfgMgr);
		
        // Create system/environment variables used by your target
        // accessed by using #[name] instead of the variable
        // DO NOT INCLUDE SECRET DATA!!!!
        HashMap<String,String> env = new HashMap<>();
		// get MySQL connection data from environment variables
        env.put("mysqlUrl",System.getenv("MYSQL_URL"));
        env.put("mysqlUser",System.getenv("MYSQL_USER"));
        
		// get KeyCloak connection data from environment variables
        env.put("authRealm",System.getenv("KC_AUTH_REALM"));
        env.put("userRealm",System.getenv("KC_USER_REALM"));
        env.put("user",System.getenv("KC_USER"));
        env.put("grantType",System.getenv("KC_GRANT"));
        env.put("clientid",System.getenv("KC_CLIENT"));

        System.out.println(env);

        // Simulates pulling data from Kubernetes Secret objects
        // translates to the secretParams section of your target configuration
		Map<String,Map<String,String>> secrets = new HashMap<>();
		Map<String,String> orchestrSecretsSource = new HashMap<>();
		
        //mysql password
        orchestrSecretsSource.put("mysqlPassword",System.getenv("MYSQL_PASSWORD"));

        //keycloak password

		secrets.put("orchestra-secrets-source",orchestrSecretsSource);
        orchestrSecretsSource.put("kcpassword",System.getenv("KC_PASSWORD"));

        // load helper functions
        LoadTargetFromYAML.loadJsFromYaml(cfgMgr,System.getProperty("user.dir") + "/src/test/yaml/kcfunctions.yaml",env);

        // load the target from YAML
		appdb = (BasicDB) LoadTargetFromYAML.addTargetFromYaml(cfgMgr,System.getProperty("user.dir") + "/src/test/yaml/appdb.yaml",env,secrets);
        jstargetsimple = (JavaScriptTarget) LoadTargetFromYAML.loadFromYAML(cfgMgr,System.getProperty("user.dir") + "/src/test/yaml/kc-target-lookup.yaml",env,secrets);
        jstarget = (JavaScriptTarget) LoadTargetFromYAML.loadFromYAML(cfgMgr,System.getProperty("user.dir") + "/src/test/yaml/keycloak-target.yaml",env,secrets);
        
        
        
    }

    @AfterAll
	public static void tearDownAfterClass() throws Exception {
        //jstarget.shutdown();
		appdb.shutdown();
		
	}

    @Test
    @DisplayName("Validate the connection to the database")
    public  void testDatabase() throws Exception {
        User doesNotExist = appdb.findUser("doesnotexist",new HashSet<>(),new HashMap<>());
        assertNull(doesNotExist);
    }

    @Test
    @DisplayName("Validate a search of keycloak against the partially implemented dev target")
    public void testSimpleKcLookup() throws Exception {
        User mmosley = jstargetsimple.findUser("mmosley", new HashSet<>(),new HashMap<>());
        assertNotNull(mmosley);
        assertEquals("mmosley",mmosley.getUserID());
    }

    @Test
    @DisplayName("Find existing user")
	public void testFindUser() throws Exception {
		HashSet<String> attributes = new HashSet<String>();
		attributes.add("id");
		attributes.add("username");
		attributes.add("firstName");
		attributes.add("email");
		attributes.add("lastName");

		User fromkc = jstarget.findUser("mmosley",attributes,request);
		checkmmosley(fromkc);

		fromkc = jstarget.lookupUserByLogin("mmosley");
		checkmmosley(fromkc);

		fromkc = jstarget.lookupUserById("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203");
		checkmmosley(fromkc);

		// search for all users
		List<User> res = jstarget.searchUsers("(&(objectClass=inetOrgPerson)(id=*))");
		assertNotNull(res);
		assertEquals(1, res.size());
		checkmmosley(fromkc);

		// test a search by id
		res = jstarget.searchUsers("(&(objectClass=inetOrgPerson)(id=aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203))");
		assertNotNull(res);
		assertEquals(1, res.size());
		fromkc = res.get(0);
		checkmmosley(fromkc);
	}


    @Test
    @DisplayName("Lookup groups by name")
	public void testFindGroups() throws Exception {
		Group group1 = jstarget.lookupGroupById("group1");
		assertNotNull(group1);
		assertEquals("group1",group1.getName());
		assertEquals("group1",group1.getId());
		assertEquals(1,group1.getMembers().size());
		assertTrue(group1.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));

		Group group2 = jstarget.lookupGroupById("group2");
		assertNotNull(group2);
		assertEquals("group2",group2.getName());
		assertEquals("group2",group2.getId());
		assertEquals(0,group2.getMembers().size());

		Group group3 = jstarget.lookupGroupByName("group3");
		assertNotNull(group3);
		assertEquals("group3",group3.getName());
		assertEquals("group3",group3.getId());
		assertEquals(1,group3.getMembers().size());
		assertTrue(group3.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));

		group1 = jstarget.lookupGroupByName("group1");
		assertNotNull(group1);
		assertEquals("group1",group1.getName());
		assertEquals("group1",group1.getId());
		assertEquals(1,group1.getMembers().size());
		assertTrue(group1.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));

		group2 = jstarget.lookupGroupByName("group2");
		assertNotNull(group2);
		assertEquals("group2",group2.getName());
		assertEquals("group2",group2.getId());
		assertEquals(0,group2.getMembers().size());

		group3 = jstarget.lookupGroupByName("group3");
		assertNotNull(group3);
		assertEquals("group3",group3.getName());
		assertEquals("group3",group3.getId());
		assertEquals(1,group3.getMembers().size());
		assertTrue(group3.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));

		List<Group> res = jstarget.searchGroups("(&(objectClass=inetOrgPerson)(name=*))");
		assertNotNull(res);
		assertEquals(3, res.size());

		group1 = res.get(0);
		assertNotNull(group1);
		assertEquals("group1",group1.getName());
		assertEquals("group1",group1.getId());
		assertEquals(1,group1.getMembers().size());
		assertTrue(group1.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));

		group2 = res.get(1);
		assertNotNull(group2);
		assertEquals("group2",group2.getName());
		assertEquals("group2",group2.getId());
		assertEquals(0,group2.getMembers().size());

		group3 = res.get(2);
		assertNotNull(group3);
		assertEquals("group3",group3.getName());
		assertEquals("group3",group3.getId());
		assertEquals(1,group3.getMembers().size());
		assertTrue(group3.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));

		res = jstarget.searchGroups("(&(objectClass=inetOrgPerson)(username=aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203))");
		assertNotNull(res);
 		assertEquals(2, res.size());

		group1 = res.get(0);
		assertNotNull(group1);
		assertEquals("group1",group1.getName());
		assertEquals("group1",group1.getId());
		assertEquals(1,group1.getMembers().size());
		assertTrue(group1.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));


		group3 = res.get(1);
		assertNotNull(group3);
		assertEquals("group3",group3.getName());
		assertEquals("group3",group3.getId());
		assertEquals(1,group3.getMembers().size());
		assertTrue(group3.getMembers().contains("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203"));


	}

    @Test
    @DisplayName("User lifecycle: create, update, and delete")
	public void createUpdateDelete() throws Exception {
		HashSet<String> attributes = new HashSet<String>();
		attributes.add("id");
		attributes.add("username");
		attributes.add("firstName");
		attributes.add("email");
		attributes.add("lastName");

		User newUser = new User("jjackson");
		newUser.getAttribs().put("username",new Attribute("username","jjackson"));
		newUser.getAttribs().put("firstName",new Attribute("firstName","Jennifer"));
		newUser.getAttribs().put("lastName",new Attribute("lastName","Jackson"));
		newUser.getAttribs().put("email",new Attribute("email","jjackson@nodomain.io"));

		jstarget.createUser(newUser,attributes,request);

		User fromkc = jstarget.lookupUserByLogin("jjackson");
		assertNotNull(fromkc);
		assertEquals("jjackson",fromkc.getUserID());
		assertEquals("jjackson",fromkc.getAttribs().get("username").getValues().get(0));
		assertEquals("Jennifer",fromkc.getAttribs().get("firstName").getValues().get(0));
		assertEquals("Jackson",fromkc.getAttribs().get("lastName").getValues().get(0));
		assertEquals("jjackson@nodomain.io",fromkc.getAttribs().get("email").getValues().get(0));

		fromkc.getAttribs().put("firstName",new Attribute("firstName","NotJennifer"));
		fromkc.getAttribs().remove("lastName");

		jstarget.syncUser(fromkc,false,attributes,request);

		fromkc = jstarget.lookupUserByLogin("jjackson");
		assertNotNull(fromkc);
		assertEquals("jjackson",fromkc.getUserID());
		assertEquals("jjackson",fromkc.getAttribs().get("username").getValues().get(0));
		assertEquals("NotJennifer",fromkc.getAttribs().get("firstName").getValues().get(0));
		assertNull(fromkc.getAttribs().get("lastName"));
		assertEquals("jjackson@nodomain.io",fromkc.getAttribs().get("email").getValues().get(0));


		jstarget.deleteUser(fromkc,request);
		fromkc = jstarget.lookupUserByLogin("jjackson");
		assertNull(fromkc);

	}

    @Test
    @DisplayName("Validate the boolean functions used by the SCIM 2.0 adapter")
	public void testBooleanFunctions() throws Exception {
		assertTrue(jstarget.isGroupMembersUniqueIds());
		assertFalse(jstarget.isUniqueIdTremoloId());
		assertTrue(jstarget.isGroupIdUniqueId());
	}

    // helper methods
    private static void checkmmosley(User fromkc) {
		assertNotNull(fromkc);
		assertEquals("mmosley", fromkc.getUserID());
		assertEquals("mmosley", fromkc.getAttribs().get("username").getValues().get(0));
		assertEquals("aeb1e888-6be1-4fc0-aa1c-64ee9d9fd203", fromkc.getAttribs().get("id").getValues().get(0));
		assertEquals("Matt", fromkc.getAttribs().get("firstName").getValues().get(0));
		assertEquals("Mosley", fromkc.getAttribs().get("lastName").getValues().get(0));
		assertEquals("mmosley@nodomain.io", fromkc.getAttribs().get("email").getValues().get(0));

		assertEquals(2,fromkc.getGroups().size());
		assertTrue(fromkc.getGroups().contains("group1"));
		assertTrue(fromkc.getGroups().contains("group3"));
	}
    
}